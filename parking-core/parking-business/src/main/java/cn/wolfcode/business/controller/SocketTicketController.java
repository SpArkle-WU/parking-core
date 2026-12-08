package cn.wolfcode.business.controller;
import cn.wolfcode.business.security.SocketAccess;
import cn.wolfcode.common.core.domain.AjaxResult;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/business/socketTicket")
public class SocketTicketController {
    private final SocketAccess access;
    public SocketTicketController(SocketAccess access) { this.access=access; }
    @PostMapping public AjaxResult issue() { return AjaxResult.success("OK", access.issue()); }
}
