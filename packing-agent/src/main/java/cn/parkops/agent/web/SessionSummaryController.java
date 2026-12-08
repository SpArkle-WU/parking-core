package cn.parkops.agent.web;

import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.domain.SessionSummaryRequest;
import cn.parkops.agent.domain.SessionSummaryResponse;
import cn.parkops.agent.service.SessionSummaryService;
import cn.parkops.agent.service.SessionConversationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent/session")
public class SessionSummaryController {
    private final ParkingBusinessOperations business;
    private final SessionSummaryService summaryService;
    private final SessionConversationService conversations;

    public SessionSummaryController(ParkingBusinessOperations business, SessionSummaryService summaryService, SessionConversationService conversations) {
        this.business = business;
        this.summaryService = summaryService;
        this.conversations = conversations;
    }

    @PostMapping("/summary")
    public SessionSummaryResponse summarize(
            @Valid @RequestBody SessionSummaryRequest request,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        long userId = business.currentUser(authorization).userId();
        SessionSummaryResponse response = summaryService.summarize(request.sessionId(), request.conversation());
        conversations.generatedSummary(String.valueOf(userId), request.sessionId(), response.title(), response.summary());
        return response;
    }
}
