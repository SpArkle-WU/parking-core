package cn.parkops.agent.web;

import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.service.SessionConversationService;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agent/session")
@Validated
public class SessionHistoryController {
    private final ParkingBusinessOperations business;
    private final SessionConversationService conversations;

    public SessionHistoryController(ParkingBusinessOperations business, SessionConversationService conversations) {
        this.business = business;
        this.conversations = conversations;
    }

    @GetMapping("/{sessionId}")
    public SessionHistoryResponse history(
            @PathVariable @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String sessionId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        long userId = business.currentUser(authorization).userId();
        return new SessionHistoryResponse(sessionId, conversations.history(String.valueOf(userId), sessionId));
    }

    @GetMapping
    public List<SessionConversationService.SessionTranscript> sessions(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        long userId = business.currentUser(authorization).userId();
        return conversations.sessions(String.valueOf(userId));
    }

    @DeleteMapping("/{sessionId}")
    public SessionConversationService.DeleteResult delete(
            @PathVariable @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String sessionId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        long userId = business.currentUser(authorization).userId();
        return conversations.delete(String.valueOf(userId), sessionId);
    }

    @PutMapping("/{sessionId}/title")
    public void rename(@PathVariable @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String sessionId,
                       @Valid @RequestBody RenameRequest request,
                       @RequestHeader(value = "Authorization", required = false) String authorization) {
        long userId = business.currentUser(authorization).userId();
        conversations.rename(String.valueOf(userId), sessionId, request.title());
    }

    public record SessionHistoryResponse(String sessionId, List<SessionConversationService.SessionMessage> messages) { }
    public record RenameRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 30) String title) { }
}
