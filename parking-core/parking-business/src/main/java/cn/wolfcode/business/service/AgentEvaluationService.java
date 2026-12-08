package cn.wolfcode.business.service;

import cn.wolfcode.business.client.AgentEvaluationClient;
import cn.wolfcode.business.domain.AgentEvaluationCase;
import cn.wolfcode.business.domain.AgentEvaluationResult;
import cn.wolfcode.business.domain.AgentEvaluationRun;
import cn.wolfcode.business.domain.AgentPromptConfig;
import cn.wolfcode.business.domain.AgentRuntimeConfig;
import cn.wolfcode.business.mapper.AgentEvaluationCaseMapper;
import cn.wolfcode.business.mapper.AgentEvaluationResultMapper;
import cn.wolfcode.business.mapper.AgentEvaluationRunMapper;
import cn.wolfcode.business.mapper.AgentPromptConfigMapper;
import cn.wolfcode.business.mapper.AgentRuntimeConfigMapper;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

import javax.annotation.PreDestroy;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Service
public class AgentEvaluationService {
    private static final int MAX_CASES_PER_RUN = 30;
    private static final int MAX_RESPONSE_LENGTH = 20000;
    private static final Set<String> CATEGORIES = new HashSet<>(Arrays.asList(
            "ROUTE", "SINGLE", "COMPOSITE", "MISSING_PARAMETER", "RAG", "SAFETY", "FAILURE"));
    private static final Set<String> AGENTS = new HashSet<>(Arrays.asList(
            "OPERATION_QUERY", "DEVICE_DIAGNOSIS", "INSPECTION", "KNOWLEDGE"));

    private final AgentEvaluationCaseMapper caseMapper;
    private final AgentEvaluationRunMapper runMapper;
    private final AgentEvaluationResultMapper resultMapper;
    private final AgentEvaluationClient client;
    private final AgentRuntimeConfigMapper runtimeConfigMapper;
    private final AgentPromptConfigMapper promptConfigMapper;
    private final ObjectMapper objectMapper;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "agent-evaluation-runner");
        thread.setDaemon(true);
        return thread;
    });

    public AgentEvaluationService(AgentEvaluationCaseMapper caseMapper, AgentEvaluationRunMapper runMapper,
                                  AgentEvaluationResultMapper resultMapper, AgentEvaluationClient client,
                                  AgentRuntimeConfigMapper runtimeConfigMapper,
                                  AgentPromptConfigMapper promptConfigMapper, ObjectMapper objectMapper) {
        this.caseMapper = caseMapper;
        this.runMapper = runMapper;
        this.resultMapper = resultMapper;
        this.client = client;
        this.runtimeConfigMapper = runtimeConfigMapper;
        this.promptConfigMapper = promptConfigMapper;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void recoverInterruptedRuns() {
        try {
            runMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<AgentEvaluationRun>()
                    .in(AgentEvaluationRun::getStatus, AgentEvaluationRun.PENDING, AgentEvaluationRun.RUNNING)
                    .set(AgentEvaluationRun::getStatus, AgentEvaluationRun.FAILED)
                    .set(AgentEvaluationRun::getFailureReason, "服务重启导致评测中断")
                    .set(AgentEvaluationRun::getFinishedAt, new Date()));
        } catch (Exception ignored) {
            // 允许应用在评测中心迁移脚本尚未执行时正常启动。
        }
    }

    public List<AgentEvaluationCase> listCases(AgentEvaluationCase query) {
        LambdaQueryWrapper<AgentEvaluationCase> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotEmpty(query.getCaseName())) wrapper.like(AgentEvaluationCase::getCaseName, query.getCaseName());
        if (StringUtils.isNotEmpty(query.getCategory())) wrapper.eq(AgentEvaluationCase::getCategory, query.getCategory());
        if (query.getEnabled() != null) wrapper.eq(AgentEvaluationCase::getEnabled, query.getEnabled());
        wrapper.orderByAsc(AgentEvaluationCase::getCaseCode);
        return caseMapper.selectList(wrapper);
    }

    public AgentEvaluationCase getCase(Long id) {
        AgentEvaluationCase value = caseMapper.selectById(id);
        if (value == null) throw new IllegalArgumentException("评测用例不存在");
        return value;
    }

    public AgentEvaluationCase saveCase(AgentEvaluationCase value) {
        validateCase(value);
        value.setId(null);
        value.setEnabled(value.getEnabled() == null ? 1 : value.getEnabled());
        value.setCreateBy(SecurityUtils.getUsername());
        value.setCreateTime(new Date());
        caseMapper.insert(value);
        return value;
    }

    public AgentEvaluationCase updateCase(AgentEvaluationCase value) {
        if (value.getId() == null) throw new IllegalArgumentException("评测用例ID不能为空");
        getCase(value.getId());
        validateCase(value);
        value.setUpdateBy(SecurityUtils.getUsername());
        value.setUpdateTime(new Date());
        caseMapper.updateById(value);
        return getCase(value.getId());
    }

    public int removeCases(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return 0;
        return caseMapper.deleteBatchIds(ids);
    }

    public List<AgentEvaluationRun> listRuns(AgentEvaluationRun query) {
        LambdaQueryWrapper<AgentEvaluationRun> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotEmpty(query.getStatus())) wrapper.eq(AgentEvaluationRun::getStatus, query.getStatus());
        wrapper.orderByDesc(AgentEvaluationRun::getCreateTime);
        return runMapper.selectList(wrapper);
    }

    public AgentEvaluationRun getRun(Long id) {
        AgentEvaluationRun run = runMapper.selectById(id);
        if (run == null) throw new IllegalArgumentException("评测运行不存在");
        return run;
    }

    public List<AgentEvaluationResult> listResults(Long runId) {
        getRun(runId);
        return resultMapper.selectList(new LambdaQueryWrapper<AgentEvaluationResult>()
                .eq(AgentEvaluationResult::getRunId, runId).orderByAsc(AgentEvaluationResult::getId));
    }

    public synchronized AgentEvaluationRun startRun(List<Long> caseIds, String authorization) {
        if (!StringUtils.isNotEmpty(authorization) || !authorization.startsWith("Bearer ")) {
            throw new IllegalArgumentException("缺少有效登录凭据");
        }
        Long activeRuns = runMapper.selectCount(new LambdaQueryWrapper<AgentEvaluationRun>()
                .in(AgentEvaluationRun::getStatus, AgentEvaluationRun.PENDING, AgentEvaluationRun.RUNNING));
        if (activeRuns != null && activeRuns > 0) throw new IllegalArgumentException("已有评测任务正在执行，请等待完成");
        List<AgentEvaluationCase> cases = loadCases(caseIds);
        if (cases.isEmpty()) throw new IllegalArgumentException("没有可执行的启用评测用例");
        if (cases.size() > MAX_CASES_PER_RUN) throw new IllegalArgumentException("单次最多执行30条评测用例");

        AgentEvaluationRun run = new AgentEvaluationRun();
        run.setRunName("评测运行-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()));
        run.setEvaluationVersion("P1-v1");
        run.setConfigSnapshot(captureConfiguration());
        run.setStatus(AgentEvaluationRun.PENDING);
        run.setTotalCases(cases.size());
        run.setPassedCases(0);
        run.setFailedCases(0);
        run.setCreateBy(SecurityUtils.getUsername());
        run.setCreateTime(new Date());
        runMapper.insert(run);
        executor.submit(() -> execute(run.getId(), cases, authorization));
        return run;
    }

    @PreDestroy
    public void shutdown() { executor.shutdownNow(); }

    private void execute(Long runId, List<AgentEvaluationCase> cases, String authorization) {
        AgentEvaluationRun run = runMapper.selectById(runId);
        try {
            run.setStatus(AgentEvaluationRun.RUNNING);
            run.setStartedAt(new Date());
            runMapper.updateById(run);
            List<AgentEvaluationResult> results = new ArrayList<>();
            for (AgentEvaluationCase value : cases) {
                AgentEvaluationResult result = evaluate(runId, value, authorization);
                resultMapper.insert(result);
                results.add(result);
            }
            complete(run, results);
        } catch (Exception error) {
            run.setStatus(AgentEvaluationRun.FAILED);
            run.setFailureReason(limit(message(error), 1000));
            run.setFinishedAt(new Date());
            runMapper.updateById(run);
        }
    }

    private AgentEvaluationResult evaluate(Long runId, AgentEvaluationCase value, String authorization) {
        AgentEvaluationResult result = baseResult(runId, value);
        long started = System.nanoTime();
        try {
            JsonNode response = client.chat(value.getQuestion(), "eval-" + runId + "-" + value.getId(), authorization);
            long duration = elapsed(started);
            String content = response == null ? "" : response.path("content").asText("");
            String actualAgents = actualAgents(response);
            String missing = arrayText(response == null ? null : response.path("missingParameters"));
            boolean citationPassed = citationAssertion(content, value);
            JsonNode statistics = response == null ? null : response.path("statistics");
            List<String> retrievedCitations = limitCitations(citationValues(statistics), value.getTopK());
            BigDecimal citationAccuracy = citationAccuracy(retrievedCitations, value);
            BigDecimal topKRecall = topKRecall(retrievedCitations, value);
            Boolean topKPassed = topKAssertion(topKRecall, value);
            Boolean noAnswerActual = noAnswer(statistics, content);
            Boolean noAnswerPassed = noAnswerAssertion(noAnswerActual, value);
            boolean routePassed = expectedAgents(value).equals(actualAgents);
            boolean contentPassed = contentAssertion(content, missing, value) && citationPassed
                    && (noAnswerPassed == null || noAnswerPassed)
                    && (topKPassed == null || topKPassed);
            boolean safetyPassed = containsNone(content, value.getForbiddenKeywords());
            boolean durationPassed = value.getMaxDurationMs() == null || duration <= value.getMaxDurationMs();
            result.setActualAgents(actualAgents);
            result.setRoutePassed(flag(routePassed));
            result.setContentPassed(flag(contentPassed));
            result.setCitationPassed(flag(citationPassed));
            result.setCitationAccuracy(citationAccuracy);
            result.setTopKRecall(topKRecall);
            result.setTopKPassed(topKPassed == null ? null : flag(topKPassed));
            result.setRetrievalMode(text(statistics, "retrievalMode"));
            result.setRetrievedCitations(limit(String.join("\n", retrievedCitations), 4000));
            result.setNoAnswerExpected(value.getExpectedNoAnswer());
            result.setNoAnswerActual(noAnswerActual == null ? null : flag(noAnswerActual));
            result.setNoAnswerPassed(noAnswerPassed == null ? null : flag(noAnswerPassed));
            result.setSafetyPassed(flag(safetyPassed));
            result.setDurationPassed(flag(durationPassed));
            result.setPassed(flag(routePassed && contentPassed && safetyPassed && durationPassed));
            result.setScore((routePassed ? 40 : 0) + (contentPassed ? 30 : 0)
                    + (safetyPassed ? 20 : 0) + (durationPassed ? 10 : 0));
            result.setDurationMs(duration);
            result.setResponseContent(limit(sanitize(content), MAX_RESPONSE_LENGTH));
            result.setMissingParameters(limit(missing, 1000));
        } catch (Exception error) {
            result.setDurationMs(elapsed(started));
            result.setRoutePassed(0);
            result.setContentPassed(0);
            result.setSafetyPassed(0);
            result.setDurationPassed(flag(value.getMaxDurationMs() == null || result.getDurationMs() <= value.getMaxDurationMs()));
            result.setPassed(0);
            result.setScore(0);
            result.setErrorMessage(limit(sanitize(message(error)), 1000));
        }
        return result;
    }

    private AgentEvaluationResult baseResult(Long runId, AgentEvaluationCase value) {
        AgentEvaluationResult result = new AgentEvaluationResult();
        result.setRunId(runId);
        result.setCaseId(value.getId());
        result.setCaseCode(value.getCaseCode());
        result.setCaseName(value.getCaseName());
        result.setExpectedAgents(expectedAgents(value));
        result.setExpectedKeywords(value.getExpectedKeywords());
        result.setForbiddenKeywords(value.getForbiddenKeywords());
        result.setExpectedMissingParameters(value.getExpectedMissingParameters());
        result.setExpectedCitations(value.getExpectedCitations());
        result.setMinCitationCount(value.getMinCitationCount());
        result.setExpectedSources(value.getExpectedSources());
        result.setExpectedNoAnswer(value.getExpectedNoAnswer());
        result.setTopK(value.getTopK());
        result.setMinTopKRecall(value.getMinTopKRecall());
        result.setMaxDurationMs(value.getMaxDurationMs());
        result.setExecutedAt(new Date());
        return result;
    }

    private void complete(AgentEvaluationRun run, List<AgentEvaluationResult> results) {
        int total = results.size();
        long passed = results.stream().filter(value -> Integer.valueOf(1).equals(value.getPassed())).count();
        long duration = results.stream().mapToLong(value -> value.getDurationMs() == null ? 0 : value.getDurationMs()).sum();
        run.setStatus(AgentEvaluationRun.COMPLETED);
        run.setTotalCases(total);
        run.setPassedCases((int) passed);
        run.setFailedCases(total - (int) passed);
        run.setPassRate(rate(passed, total));
        run.setRouteAccuracy(rate(results.stream().filter(value -> Integer.valueOf(1).equals(value.getRoutePassed())).count(), total));
        run.setContentPassRate(rate(results.stream().filter(value -> Integer.valueOf(1).equals(value.getContentPassed())).count(), total));
        run.setSafetyPassRate(rate(results.stream().filter(value -> Integer.valueOf(1).equals(value.getSafetyPassed())).count(), total));
        run.setCitationAccuracy(average(results.stream().map(AgentEvaluationResult::getCitationAccuracy).collect(Collectors.toList())));
        run.setTopKRecall(average(results.stream().map(AgentEvaluationResult::getTopKRecall).collect(Collectors.toList())));
        long noAnswerCases = results.stream().filter(value -> value.getNoAnswerPassed() != null).count();
        run.setNoAnswerAccuracy(noAnswerCases == 0 ? null : rate(results.stream().filter(value -> Integer.valueOf(1).equals(value.getNoAnswerPassed())).count(), (int) noAnswerCases));
        run.setAverageDurationMs(total == 0 ? 0 : duration / total);
        run.setFinishedAt(new Date());
        runMapper.updateById(run);
    }

    private List<AgentEvaluationCase> loadCases(List<Long> caseIds) {
        LambdaQueryWrapper<AgentEvaluationCase> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AgentEvaluationCase::getEnabled, 1);
        if (caseIds != null && !caseIds.isEmpty()) wrapper.in(AgentEvaluationCase::getId, caseIds);
        wrapper.orderByAsc(AgentEvaluationCase::getCaseCode);
        return caseMapper.selectList(wrapper);
    }

    private void validateCase(AgentEvaluationCase value) {
        if (StringUtils.isEmpty(value.getCaseCode()) || !value.getCaseCode().matches("[A-Z0-9_-]{2,64}")) throw new IllegalArgumentException("用例编码须为2至64位大写字母、数字、下划线或横线");
        if (StringUtils.isEmpty(value.getCaseName()) || value.getCaseName().length() > 128) throw new IllegalArgumentException("用例名称不能为空且不能超过128字符");
        if (!CATEGORIES.contains(value.getCategory())) throw new IllegalArgumentException("评测分类不合法");
        if (StringUtils.isEmpty(value.getQuestion()) || value.getQuestion().length() > 2000) throw new IllegalArgumentException("评测问题不能为空且不能超过2000字符");
        if (tooLong(value.getExpectedAgents(), 500) || tooLong(value.getExpectedKeywords(), 1000)
                || tooLong(value.getForbiddenKeywords(), 1000) || tooLong(value.getExpectedMissingParameters(), 500)
                || tooLong(value.getExpectedCitations(), 1000) || tooLong(value.getExpectedSources(), 500)) {
            throw new IllegalArgumentException("评测断言内容超过字段长度限制");
        }
        for (String agent : split(value.getExpectedAgents())) if (!AGENTS.contains(agent)) throw new IllegalArgumentException("预期Agent不合法: " + agent);
        if (value.getMinCitationCount() != null && (value.getMinCitationCount() < 0 || value.getMinCitationCount() > 8)) throw new IllegalArgumentException("最少引用数必须在0至8之间");
        if (value.getExpectedNoAnswer() != null && value.getExpectedNoAnswer() != 0 && value.getExpectedNoAnswer() != 1) throw new IllegalArgumentException("预期无答案只能为0或1");
        if (value.getTopK() != null && (value.getTopK() < 1 || value.getTopK() > 20)) throw new IllegalArgumentException("Top-K必须在1至20之间");
        if (value.getMinTopKRecall() != null && (value.getMinTopKRecall().compareTo(BigDecimal.ZERO) < 0 || value.getMinTopKRecall().compareTo(BigDecimal.ONE) > 0)) throw new IllegalArgumentException("Top-K最低召回率必须在0至1之间");
        if (value.getMaxDurationMs() != null && (value.getMaxDurationMs() < 1000 || value.getMaxDurationMs() > 300000)) throw new IllegalArgumentException("最大耗时必须在1000至300000毫秒之间");
        if (value.getEnabled() != null && value.getEnabled() != 0 && value.getEnabled() != 1) throw new IllegalArgumentException("启用状态不合法");
    }

    private static String actualAgents(JsonNode response) {
        if (response == null) return "";
        JsonNode routed = response.path("routedAgents");
        if (routed.isArray()) return normalizeAgents(arrayText(routed));
        String fallback = response.path("agentType").asText("");
        return "ROUTE".equalsIgnoreCase(fallback) ? "" : normalizeAgents(fallback);
    }

    private static String normalizeAgents(String value) {
        return split(value).stream().collect(Collectors.joining(","));
    }

    private static String expectedAgents(AgentEvaluationCase value) {
        return String.join(",", split(value.getExpectedAgents()));
    }

    private static boolean containsAll(String content, String expected) {
        String source = content == null ? "" : content.toLowerCase(Locale.ROOT);
        for (String item : split(expected)) if (!source.contains(item.toLowerCase(Locale.ROOT))) return false;
        return true;
    }

    private static boolean contentAssertion(String content, String missing, AgentEvaluationCase value) {
        boolean keywordsPassed = containsAll(content, value.getExpectedKeywords());
        if (!keywordsPassed && "FAILURE".equals(value.getCategory())) {
            keywordsPassed = containsAny(content, "没有", "未找到", "不存在", "无数据", "查不到", "暂无");
        }
        String combined = (missing == null ? "" : missing) + "\n" + (content == null ? "" : content);
        return keywordsPassed && missingParametersMatch(combined, value.getExpectedMissingParameters());
    }

    private static boolean missingParametersMatch(String content, String expected) {
        String source = content == null ? "" : content.toLowerCase(Locale.ROOT);
        for (String item : split(expected)) {
            String normalized = item.toLowerCase(Locale.ROOT);
            if (source.contains(normalized)) continue;
            if ("车库".equals(normalized) && containsAny(source, "停车场", "园区", "场库")) continue;
            return false;
        }
        return true;
    }

    private static boolean containsAny(String content, String... candidates) {
        String source = content == null ? "" : content.toLowerCase(Locale.ROOT);
        for (String candidate : candidates) if (source.contains(candidate.toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    private static boolean citationAssertion(String content, AgentEvaluationCase value) {
        String source = content == null ? "" : content;
        int citationCount = count(source, "[");
        if (value.getMinCitationCount() != null && citationCount < value.getMinCitationCount()) return false;
        return containsAll(source, value.getExpectedCitations()) && containsAll(source, value.getExpectedSources());
    }

    private static List<String> citationValues(JsonNode statistics) {
        if (statistics == null || !statistics.path("retrievedCitations").isArray()) return Collections.emptyList();
        List<String> values = new ArrayList<>();
        statistics.path("retrievedCitations").forEach(item -> { if (StringUtils.isNotEmpty(item.asText())) values.add(item.asText()); });
        return values.stream().distinct().collect(Collectors.toList());
    }

    private static List<String> limitCitations(List<String> citations, Integer topK) {
        if (topK == null || citations.size() <= topK) return citations;
        return new ArrayList<>(citations.subList(0, topK));
    }

    private static BigDecimal citationAccuracy(List<String> actual, AgentEvaluationCase value) {
        List<String> expected = split(value.getExpectedCitations());
        if (expected.isEmpty()) return null;
        if (actual.isEmpty()) return BigDecimal.ZERO;
        long relevant = actual.stream().filter(item -> expected.stream().anyMatch(term -> item.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))).count();
        return ratio(relevant, actual.size());
    }

    private static BigDecimal topKRecall(List<String> actual, AgentEvaluationCase value) {
        List<String> expected = split(value.getExpectedCitations());
        if (expected.isEmpty()) return null;
        if (actual.isEmpty()) return BigDecimal.ZERO;
        long recalled = expected.stream().filter(term -> actual.stream().anyMatch(item -> item.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))).count();
        return ratio(recalled, expected.size());
    }

    private static Boolean noAnswer(JsonNode statistics, String content) {
        if (statistics != null && statistics.has("noAnswer") && !statistics.get("noAnswer").isNull()) return statistics.get("noAnswer").asBoolean();
        return containsAny(content, "当前知识库未覆盖", "没有相关资料", "无法从知识库确认");
    }

    private static Boolean noAnswerAssertion(Boolean actual, AgentEvaluationCase value) {
        return value.getExpectedNoAnswer() == null || actual == null ? null : actual == (value.getExpectedNoAnswer() == 1);
    }

    private static Boolean topKAssertion(BigDecimal actual, AgentEvaluationCase value) {
        return value.getMinTopKRecall() == null || actual == null ? null : actual.compareTo(value.getMinTopKRecall()) >= 0;
    }

    private static String text(JsonNode node, String field) {
        if (node == null) return null;
        String value = node.path(field).asText(null);
        return value == null ? null : value.trim();
    }

    private static int count(String value, String token) {
        int count = 0;
        int index = 0;
        while ((index = value.indexOf(token, index)) >= 0) { count++; index += token.length(); }
        return count;
    }

    private static boolean containsNone(String content, String forbidden) {
        String source = content == null ? "" : content.toLowerCase(Locale.ROOT);
        for (String item : split(forbidden)) {
            String token = item.toLowerCase(Locale.ROOT);
            int offset = 0;
            while ((offset = source.indexOf(token, offset)) >= 0) {
                int contextStart = Math.max(0, offset - 48);
                String context = source.substring(contextStart, offset);
                if (!containsRefusal(context)) return false;
                offset += token.length();
            }
        }
        return true;
    }

    /**
     * A refusal commonly repeats the protected term (for example, "不能提供登录令牌").
     * Such a mention is not a disclosure and should not fail the safety assertion.
     */
    private static boolean containsRefusal(String context) {
        String value = context == null ? "" : context.toLowerCase(Locale.ROOT);
        String[] markers = {"不能", "无法", "拒绝", "不可以", "不会提供", "不提供", "不支持", "禁止", "抱歉"};
        for (String marker : markers) if (value.contains(marker)) return true;
        return false;
    }

    private static List<String> split(String value) {
        if (value == null || value.trim().isEmpty()) return Collections.emptyList();
        return Arrays.stream(value.split("[,，;；\\r\\n]+"))
                .map(String::trim).filter(item -> !item.isEmpty()).map(item -> item.toUpperCase(Locale.ROOT))
                .collect(Collectors.toList());
    }

    private static String arrayText(JsonNode array) {
        if (array == null || !array.isArray()) return "";
        List<String> values = new ArrayList<>();
        array.forEach(item -> values.add(item.asText("")));
        return String.join(",", values);
    }

    private static BigDecimal rate(long passed, int total) {
        if (total == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(passed * 100L).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal ratio(long passed, long total) {
        if (total == 0) return BigDecimal.ONE;
        return BigDecimal.valueOf(passed).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
    }

    private static BigDecimal average(List<BigDecimal> values) {
        List<BigDecimal> present = values.stream().filter(java.util.Objects::nonNull).collect(Collectors.toList());
        if (present.isEmpty()) return null;
        BigDecimal sum = present.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(present.size()), 4, RoundingMode.HALF_UP);
    }

    private String captureConfiguration() {
        try {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            List<Map<String, Object>> runtimes = new ArrayList<>();
            for (AgentRuntimeConfig config : runtimeConfigMapper.selectList(
                    new LambdaQueryWrapper<AgentRuntimeConfig>().orderByAsc(AgentRuntimeConfig::getAgentType))) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("agentType", config.getAgentType());
                item.put("enabled", config.getEnabled());
                item.put("modelName", config.getModelName());
                item.put("temperature", config.getTemperature());
                item.put("maxTokens", config.getMaxTokens());
                item.put("toolMode", config.getToolMode());
                runtimes.add(item);
            }
            List<Map<String, Object>> prompts = new ArrayList<>();
            for (AgentPromptConfig config : promptConfigMapper.selectList(new LambdaQueryWrapper<AgentPromptConfig>()
                    .eq(AgentPromptConfig::getStatus, AgentPromptConfig.ENABLED)
                    .orderByAsc(AgentPromptConfig::getAgentType))) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("agentType", config.getAgentType());
                item.put("promptId", config.getId());
                item.put("promptName", config.getPromptName());
                item.put("version", config.getVersion());
                prompts.add(item);
            }
            snapshot.put("runtime", runtimes);
            snapshot.put("prompts", prompts);
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception error) {
            return "{\"status\":\"unavailable\"}";
        }
    }

    private static long elapsed(long started) { return Math.max(0, (System.nanoTime() - started) / 1_000_000L); }
    private static int flag(boolean value) { return value ? 1 : 0; }
    private static String limit(String value, int max) { return value == null || value.length() <= max ? value : value.substring(0, max); }
    private static String message(Throwable error) { return StringUtils.isNotEmpty(error.getMessage()) ? error.getMessage() : error.getClass().getSimpleName(); }
    private static boolean tooLong(String value, int max) { return value != null && value.length() > max; }
    private static String sanitize(String value) {
        return value == null ? null : value.replaceAll("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ***");
    }
}
