package cn.parkops.agent.service;

import cn.parkops.agent.domain.InspectionConfirmationResponse;
import cn.parkops.agent.domain.InspectionDraft;
import cn.parkops.agent.domain.InspectionDraftState;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class InspectionDraftStore {
    private static final String PREFIX = "parkops:inspection:";
    private static final Duration RESULT_TTL = Duration.ofHours(24);
    private static final Duration LOCK_TTL = Duration.ofMinutes(2);
    private static final DefaultRedisScript<Long> SAVE_LOCKED = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) ~= ARGV[1] then return 0 end "
            + "redis.call('set', KEYS[2], ARGV[2], 'EX', ARGV[3]) return 1", Long.class);
    private static final DefaultRedisScript<Long> RELEASE_LOCK = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public InspectionDraftStore(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public void saveDraft(String token, StoredDraft draft, Duration ttl) {
        // Keep terminal/expired states available for inspection; expiry is checked in the workflow.
        redis.opsForValue().set(draftKey(token), write(draft), RESULT_TTL.plus(ttl));
    }

    public void saveLocked(String token, StoredDraft draft, String owner) {
        Long updated = redis.execute(SAVE_LOCKED, List.of(lockKey(token), draftKey(token)), owner,
                write(draft), String.valueOf(RESULT_TTL.toSeconds()));
        if (!Long.valueOf(1).equals(updated)) throw new IllegalStateException("确认锁已失效，请查询状态后重试");
    }

    public Optional<StoredDraft> draft(String token) {
        return read(redis.opsForValue().get(draftKey(token)), StoredDraft.class);
    }

    public Optional<StoredResult> result(String token) {
        return read(redis.opsForValue().get(resultKey(token)), StoredResult.class);
    }

    public void saveResult(String token, StoredResult result) {
        redis.opsForValue().set(resultKey(token), write(result), RESULT_TTL);
    }

    public void deleteDraft(String token) {
        redis.delete(draftKey(token));
    }

    public String tryLock(String token) {
        String owner = UUID.randomUUID().toString();
        Boolean acquired = redis.opsForValue().setIfAbsent(lockKey(token), owner, LOCK_TTL);
        return Boolean.TRUE.equals(acquired) ? owner : null;
    }

    public void unlock(String token, String owner) {
        if (owner != null) redis.execute(RELEASE_LOCK, List.of(lockKey(token)), owner);
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("巡检草稿序列化失败", error);
        }
    }

    private <T> Optional<T> read(String value, Class<T> type) {
        if (value == null || value.isBlank()) return Optional.empty();
        try {
            return Optional.of(objectMapper.readValue(value, type));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("巡检草稿读取失败", error);
        }
    }

    private static String draftKey(String token) { return PREFIX + "draft:" + token; }
    private static String resultKey(String token) { return PREFIX + "result:" + token; }
    private static String lockKey(String token) { return PREFIX + "lock:" + token; }

    public record StoredDraft(long userId, InspectionDraft draft, Long resolutionId, Instant expiresAt,
                              InspectionDraftState state) {
        public StoredDraft {
            state = state == null ? InspectionDraftState.DRAFT : state;
        }
        public StoredDraft(long userId, InspectionDraft draft, Long resolutionId, Instant expiresAt) {
            this(userId, draft, resolutionId, expiresAt, InspectionDraftState.DRAFT);
        }
        public StoredDraft withState(InspectionDraftState next) {
            return new StoredDraft(userId, draft, resolutionId, expiresAt, next);
        }
    }
    public record StoredResult(long userId, InspectionConfirmationResponse response) {}
}
