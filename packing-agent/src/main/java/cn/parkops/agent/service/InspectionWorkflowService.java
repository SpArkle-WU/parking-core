package cn.parkops.agent.service;

import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.client.ParkingPrincipal;
import cn.parkops.agent.client.ParkingCoreException;
import cn.parkops.agent.domain.InspectionConfirmationResponse;
import cn.parkops.agent.domain.InspectionDraft;
import cn.parkops.agent.domain.InspectionDraftResponse;
import cn.parkops.agent.domain.InspectionItem;
import cn.parkops.agent.domain.InspectionDraftState;
import cn.parkops.agent.domain.InspectionDraftStatus;
import cn.parkops.agent.web.InspectionDraftUpdateRequest;
import cn.parkops.agent.web.InspectionDraftRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.HashSet;

@Service
public class InspectionWorkflowService {
    private static final Duration TOKEN_TTL = Duration.ofMinutes(10);
    private final ParkingBusinessOperations business;
    private final InspectionDraftStore store;

    public InspectionWorkflowService(ParkingBusinessOperations business, InspectionDraftStore store) {
        this.business = business;
        this.store = store;
    }

    public InspectionDraftResponse createDraft(InspectionDraftRequest request, ParkingPrincipal principal) {
        return createDraft(request, principal, null);
    }

    public InspectionDraftResponse createDraft(InspectionDraftRequest request, ParkingPrincipal principal,
                                               Long resolutionId) {
        return createDraft(request, principal, resolutionId, null, List.of());
    }

    public InspectionDraftResponse createDraft(InspectionDraftRequest request, ParkingPrincipal principal,
                                               Long resolutionId, Long alarmId, List<InspectionItem> items) {
        if (request.garageId() == null || request.garageId() <= 0 || request.deviceId() == null || request.deviceId() <= 0)
            throw new IllegalArgumentException("车库和设备ID必须为正数");
        validateItems(items);
        String inspectionType = normalizeCode(request.inspectionType(), "0", "巡检类型");
        String priority = normalizeCode(request.priority(), "1", "优先级");
        String description = StringUtils.hasText(request.description())
                ? request.description().trim() : request.question().trim();
        if (description.isBlank() || description.length() > 500) throw new IllegalArgumentException("巡检描述不能为空或超过500字符");
        Instant expiresAt = Instant.now().plus(TOKEN_TTL);
        String token = UUID.randomUUID().toString().replace("-", "");
        String orderNo = "AI" + System.currentTimeMillis() + token.substring(0, 6).toUpperCase();
        InspectionDraft draft = new InspectionDraft(orderNo, request.garageId(), request.deviceId(),
                inspectionType, priority, description, alarmId, resolutionId, items);
        store.saveDraft(token, new InspectionDraftStore.StoredDraft(
                principal.userId(), draft, resolutionId, expiresAt), TOKEN_TTL);
        return new InspectionDraftResponse(token, draft, expiresAt);
    }

    public InspectionConfirmationResponse confirm(String token, ParkingPrincipal principal, String authorization) {
        if (!StringUtils.hasText(token)) throw new IllegalArgumentException("确认令牌不能为空");
        InspectionDraftStore.StoredResult cached = store.result(token).orElse(null);
        if (cached != null) return owned(cached, principal);
        String lockOwner = store.tryLock(token);
        if (lockOwner == null) throw new IllegalStateException("确认请求正在处理中，请稍后重试");
        try {
            cached = store.result(token).orElse(null);
            if (cached != null) return owned(cached, principal);
            InspectionDraftStore.StoredDraft stored = store.draft(token)
                    .orElseThrow(() -> new IllegalArgumentException("确认令牌不存在或已过期"));
            requireOwner(stored, principal);
            // CONFIRMING is recoverable after an unknown HTTP/Redis outcome, using the same orderNo.
            if (stored.state() != InspectionDraftState.DRAFT && stored.state() != InspectionDraftState.CONFIRMING)
                throw new IllegalArgumentException("草稿已取消、被修改替换或确认，不能再次使用");
            if (stored.state() == InspectionDraftState.DRAFT && !stored.expiresAt().isAfter(Instant.now())) {
                store.saveLocked(token, stored.withState(InspectionDraftState.EXPIRED), lockOwner);
                throw new IllegalArgumentException("确认令牌已过期");
            }
            store.saveLocked(token, stored.withState(InspectionDraftState.CONFIRMING), lockOwner);
            var response = stored.resolutionId() == null
                    ? business.createInspectionOrderIdempotently(authorization, new JsonBody(stored.draft()).values())
                    : business.confirmResolutionInspection(authorization, stored.resolutionId(), new JsonBody(stored.draft()).values());
            long orderId = response.path("data").path("id").asLong(0);
            if (orderId <= 0) throw new IllegalStateException("业务服务未返回巡检工单ID");
            InspectionConfirmationResponse result = new InspectionConfirmationResponse(
                    "巡检工单已创建，可继续发起审批", orderId, response);
            store.saveResult(token, new InspectionDraftStore.StoredResult(principal.userId(), result));
            store.saveLocked(token, stored.withState(InspectionDraftState.CONFIRMED), lockOwner);
            return result;
        } finally {
            store.unlock(token, lockOwner);
        }
    }

    public InspectionDraftStatus status(String token, ParkingPrincipal principal) {
        var cached = store.result(token).orElse(null);
        if (cached != null) return new InspectionDraftStatus("CONFIRMED", null, null, owned(cached, principal).orderId());
        var stored = store.draft(token).orElseThrow(() -> new IllegalArgumentException("草稿不存在或已清理"));
        requireOwner(stored, principal);
        var state = stored.state() == InspectionDraftState.DRAFT && !stored.expiresAt().isAfter(Instant.now())
                ? InspectionDraftState.EXPIRED : stored.state();
        return new InspectionDraftStatus(state.name(), stored.draft(), stored.expiresAt(), null);
    }

    public void cancel(String token, ParkingPrincipal principal) {
        String owner = store.tryLock(token);
        if (owner == null) throw new IllegalStateException("草稿正在处理中");
        try {
            var stored = editable(token, principal);
            store.saveLocked(token, stored.withState(InspectionDraftState.CANCELLED), owner);
        } finally { store.unlock(token, owner); }
    }

    public InspectionDraftResponse update(InspectionDraftUpdateRequest request, ParkingPrincipal principal) {
        String token = request.confirmationToken();
        String owner = store.tryLock(token);
        if (owner == null) throw new IllegalStateException("草稿正在处理中");
        try {
            var stored = editable(token, principal);
            var old = stored.draft();
            List<InspectionItem> items = request.inspectionItems() == null ? old.inspectionItems() : request.inspectionItems();
            validateItems(items);
            if (stored.resolutionId() != null && items.isEmpty()) throw new IllegalArgumentException("告警巡检不能清空验证项");
            var allowed = old.inspectionItems().stream().flatMap(item -> item.citationIds().stream()).collect(java.util.stream.Collectors.toSet());
            if (items.stream().flatMap(item -> item.citationIds().stream()).anyMatch(citation -> !allowed.contains(citation)))
                throw new IllegalArgumentException("修改后的引用必须来自原始知识证据");
            String nextToken = UUID.randomUUID().toString().replace("-", "");
            var draft = new InspectionDraft(old.orderNo(), old.garageId(), old.deviceId(), old.inspectionType(),
                    normalizeCode(request.priority(), old.priority(), "优先级"), request.description().strip(),
                    old.alarmId(), old.resolutionId(), items);
            if (draft.description().isBlank() || draft.description().length() > 500) throw new IllegalArgumentException("巡检描述格式错误");
            // Invalidate first: interruption can lose a draft, but must never leave two valid confirmations.
            store.saveLocked(token, stored.withState(InspectionDraftState.REPLACED), owner);
            Instant expiry = Instant.now().plus(TOKEN_TTL);
            store.saveDraft(nextToken, new InspectionDraftStore.StoredDraft(principal.userId(), draft, stored.resolutionId(), expiry), TOKEN_TTL);
            return new InspectionDraftResponse(nextToken, draft, expiry);
        } finally { store.unlock(token, owner); }
    }

    private InspectionDraftStore.StoredDraft editable(String token, ParkingPrincipal principal) {
        if (store.result(token).isPresent()) throw new IllegalArgumentException("草稿已确认，不允许修改或取消");
        var stored = store.draft(token).orElseThrow(() -> new IllegalArgumentException("草稿不存在"));
        requireOwner(stored, principal);
        if (stored.state() != InspectionDraftState.DRAFT || !stored.expiresAt().isAfter(Instant.now()))
            throw new IllegalArgumentException("仅有效的待确认草稿允许修改或取消");
        return stored;
    }

    private static void requireOwner(InspectionDraftStore.StoredDraft stored, ParkingPrincipal principal) {
        if (stored.userId() != principal.userId()) throw new ParkingCoreException(403, "确认令牌不属于当前用户");
    }

    private static void validateItems(List<InspectionItem> items) {
        if (items == null || items.size() > 10) throw new IllegalArgumentException("巡检项不能超过10项");
        var ids = new HashSet<String>();
        for (var item : items) {
            if (item == null || item.id() == null || !item.id().matches("V[1-9][0-9]?") || !ids.add(item.id())
                    || item.action() == null || item.action().isBlank() || item.action().length() > 180
                    || item.expectedResult() == null || item.expectedResult().isBlank() || item.expectedResult().length() > 180
                    || item.citationIds().size() > 8 || item.citationIds().stream().anyMatch(c -> c == null || c.isBlank() || c.length() > 1000))
                throw new IllegalArgumentException("巡检验证项格式错误");
        }
    }

    public InspectionConfirmationResponse submitAudit(long orderId, long assigneeId, String authorization) {
        if (orderId <= 0 || assigneeId <= 0) throw new IllegalArgumentException("工单ID和审批人ID必须为正数");
        return new InspectionConfirmationResponse("巡检工单审批已发起", orderId,
                business.submitInspectionAudit(authorization, orderId, assigneeId));
    }

    private static InspectionConfirmationResponse owned(InspectionDraftStore.StoredResult stored,
                                                        ParkingPrincipal principal) {
        if (stored.userId() != principal.userId()) {
            throw new ParkingCoreException(403, "确认令牌不属于当前用户");
        }
        return stored.response();
    }

    private static String normalizeCode(String value, String fallback, String label) {
        if (!StringUtils.hasText(value)) return fallback;
        String normalized = value.trim();
        if (!normalized.matches("巡检类型".equals(label) ? "[012]" : "[0123]")) throw new IllegalArgumentException(label + "编码不支持");
        return normalized;
    }

    private record JsonBody(InspectionDraft draft) {
        Map<String, ?> values() {
            return Map.of("orderNo", draft.orderNo(), "garageId", draft.garageId(), "deviceId", draft.deviceId(),
                    "inspectionType", draft.inspectionType(), "priority", draft.priority(),
                    "description", draft.description(), "inspectionItems", draft.inspectionItems());
        }
    }
}
