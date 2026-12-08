package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.AgentPromptConfig;
import cn.wolfcode.business.domain.AgentRuntimeConfig;
import cn.wolfcode.business.service.IAgentConfigService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import java.util.List;

@RestController
@RequestMapping("/business/agentConfig")
public class AgentConfigController extends BaseController {
    private final IAgentConfigService service;
    private final String configToken;

    public AgentConfigController(IAgentConfigService service,
                                 @Value("${parkops.agent.config-token:}") String configToken) {
        this.service = service;
        this.configToken = configToken == null ? "" : configToken;
    }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:list')")
    @GetMapping("/prompt/list")
    public TableDataInfo promptList(AgentPromptConfig query) { startPage(); return getDataTable(service.listPrompts(query)); }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:query')")
    @GetMapping("/prompt/{id}")
    public AjaxResult prompt(@PathVariable Long id) { return success(service.getPrompt(id)); }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:add')")
    @PostMapping("/prompt")
    public AjaxResult addPrompt(@RequestBody AgentPromptConfig config) { return success(service.savePrompt(config)); }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:edit')")
    @PutMapping("/prompt/{id}")
    public AjaxResult editPrompt(@PathVariable Long id, @RequestBody AgentPromptConfig config) { config.setId(id); return success(service.updatePrompt(config)); }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:publish')")
    @PutMapping("/prompt/{id}/enable")
    public AjaxResult enablePrompt(@PathVariable Long id) { return toAjax(service.enablePrompt(id)); }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:publish')")
    @PutMapping("/prompt/{id}/disable")
    public AjaxResult disablePrompt(@PathVariable Long id) { return toAjax(service.disablePrompt(id)); }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:list')")
    @GetMapping("/runtime/list")
    public AjaxResult runtimeList() { return success(service.listRuntimeConfigs()); }

    @PreAuthorize("@ss.hasPermi('business:agentConfig:edit')")
    @PutMapping("/runtime/{agentType}")
    public AjaxResult editRuntime(@PathVariable String agentType, @RequestBody AgentRuntimeConfig config) {
        config.setAgentType(agentType);
        return success(service.updateRuntimeConfig(config));
    }

    /** Agent 服务只读取启用项；写操作仍走上面的后台权限接口。 */
    @GetMapping("/runtime/public")
    public AjaxResult publicRuntime(@RequestHeader(value = "X-ParkOps-Agent-Key", required = false) String token,
                                    HttpServletRequest request) {
        if (!authorized(token, request.getRemoteAddr())) return AjaxResult.error(403, "Agent 配置读取凭据无效");
        return success(service.listPublicRuntimeConfigs());
    }

    private boolean authorized(String token, String remoteAddress) {
        if (configToken.isEmpty()) {
            return "127.0.0.1".equals(remoteAddress) || "::1".equals(remoteAddress)
                    || "0:0:0:0:0:0:0:1".equals(remoteAddress);
        }
        return token != null && MessageDigest.isEqual(configToken.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }
}
