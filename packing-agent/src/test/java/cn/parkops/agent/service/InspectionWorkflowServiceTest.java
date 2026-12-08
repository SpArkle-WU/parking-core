package cn.parkops.agent.service;

import cn.parkops.agent.client.*;
import cn.parkops.agent.domain.*;
import cn.parkops.agent.web.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InspectionWorkflowServiceTest {
    static final ParkingPrincipal OWNER = new ParkingPrincipal(7, "operator");
    static final InspectionDraftRequest REQUEST = new InspectionDraftRequest("检查灯具", 2L, 17L, "1", "1", "验证电源");
    static final List<InspectionItem> ITEMS = List.of(new InspectionItem("V1", "断电检查接线", "接线牢固", List.of("manual/v2")));

    @Test void editingInvalidatesOldTokenAndCancellationBlocksConfirmation() {
        var store = new MemoryStore();
        var business = mock(ParkingBusinessOperations.class);
        var service = new InspectionWorkflowService(business, store);
        var original = service.createDraft(REQUEST, OWNER, 11L, 5L, ITEMS);
        var updated = service.update(new InspectionDraftUpdateRequest(original.confirmationToken(), "人工核对后检查", "2", null), OWNER);
        assertThat(updated.confirmationToken()).isNotEqualTo(original.confirmationToken());
        assertThat(updated.draft().inspectionItems()).isEqualTo(ITEMS);
        assertThat(service.status(original.confirmationToken(), OWNER).state()).isEqualTo("REPLACED");
        assertThatThrownBy(() -> service.confirm(original.confirmationToken(), OWNER, "Bearer token")).isInstanceOf(IllegalArgumentException.class);
        service.cancel(updated.confirmationToken(), OWNER);
        assertThat(service.status(updated.confirmationToken(), OWNER).state()).isEqualTo("CANCELLED");
        assertThatThrownBy(() -> service.confirm(updated.confirmationToken(), OWNER, "Bearer token")).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(business);
    }

    @Test void expiredAndWrongUserCannotConfirmAndBusyLockCannotRace() {
        var store = new MemoryStore();
        var business = mock(ParkingBusinessOperations.class);
        var service = new InspectionWorkflowService(business, store);
        var draft = service.createDraft(REQUEST, OWNER);
        assertThatThrownBy(() -> service.confirm(draft.confirmationToken(), new ParkingPrincipal(8, "other"), "Bearer token"))
                .isInstanceOf(ParkingCoreException.class);
        var value = store.drafts.get(draft.confirmationToken());
        store.drafts.put(draft.confirmationToken(), new InspectionDraftStore.StoredDraft(7, value.draft(), null, Instant.now().minusSeconds(1)));
        assertThat(service.status(draft.confirmationToken(), OWNER).state()).isEqualTo("EXPIRED");
        assertThatThrownBy(() -> service.confirm(draft.confirmationToken(), OWNER, "Bearer token")).isInstanceOf(IllegalArgumentException.class);
        var fresh = service.createDraft(REQUEST, OWNER);
        store.tryLock(fresh.confirmationToken());
        assertThatThrownBy(() -> service.confirm(fresh.confirmationToken(), OWNER, "Bearer token")).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(business);
    }

    @Test void unknownHttpOutcomeRetriesSameOrderAndResultIsIdempotent() throws Exception {
        var store = new MemoryStore();
        var business = mock(ParkingBusinessOperations.class);
        var service = new InspectionWorkflowService(business, store);
        var draft = service.createDraft(REQUEST, OWNER, 11L, 5L, ITEMS);
        when(business.confirmResolutionInspection(anyString(), eq(11L), anyMap()))
                .thenThrow(new ParkingCoreException(502, "response lost"))
                .thenReturn(new ObjectMapper().readTree("{\"data\":{\"id\":88}}"));
        assertThatThrownBy(() -> service.confirm(draft.confirmationToken(), OWNER, "Bearer token")).isInstanceOf(ParkingCoreException.class);
        assertThat(service.status(draft.confirmationToken(), OWNER).state()).isEqualTo("CONFIRMING");
        assertThatThrownBy(() -> service.cancel(draft.confirmationToken(), OWNER)).isInstanceOf(IllegalArgumentException.class);
        // Confirmation intent was recorded before its expiry; retry is recovery, not fresh consent.
        var stored = store.drafts.get(draft.confirmationToken());
        store.drafts.put(draft.confirmationToken(), new InspectionDraftStore.StoredDraft(7, stored.draft(), 11L,
                Instant.now().minusSeconds(1), InspectionDraftState.CONFIRMING));
        assertThat(service.confirm(draft.confirmationToken(), OWNER, "Bearer token").orderId()).isEqualTo(88);
        assertThat(service.confirm(draft.confirmationToken(), OWNER, "Bearer token").orderId()).isEqualTo(88);
        assertThat(service.status(draft.confirmationToken(), OWNER).state()).isEqualTo("CONFIRMED");
        verify(business, times(2)).confirmResolutionInspection(eq("Bearer token"), eq(11L), argThat(body ->
                draft.draft().orderNo().equals(body.get("orderNo")) && ITEMS.equals(body.get("inspectionItems"))));
        verify(business, never()).linkAlarmResolutionOrder(anyString(), anyLong(), anyLong());
    }

    @Test void cannotInventCitationsOrClearAlarmChecklistDuringEdit() {
        var service = new InspectionWorkflowService(mock(ParkingBusinessOperations.class), new MemoryStore());
        var draft = service.createDraft(REQUEST, OWNER, 11L, 5L, ITEMS);
        assertThatThrownBy(() -> service.update(new InspectionDraftUpdateRequest(draft.confirmationToken(), "检查", "1", List.of()), OWNER))
                .isInstanceOf(IllegalArgumentException.class);
        var fake = List.of(new InspectionItem("V1", "检查", "正常", List.of("invented")));
        assertThatThrownBy(() -> service.update(new InspectionDraftUpdateRequest(draft.confirmationToken(), "检查", "1", fake), OWNER))
                .isInstanceOf(IllegalArgumentException.class);
    }

    static class MemoryStore extends InspectionDraftStore {
        final Map<String, StoredDraft> drafts = new ConcurrentHashMap<>();
        final Map<String, StoredResult> results = new ConcurrentHashMap<>();
        final Map<String, String> locks = new ConcurrentHashMap<>();
        MemoryStore() { super(null, new ObjectMapper().findAndRegisterModules()); }
        @Override public void saveDraft(String token, StoredDraft draft, Duration ttl) { drafts.put(token, draft); }
        @Override public Optional<StoredDraft> draft(String token) { return Optional.ofNullable(drafts.get(token)); }
        @Override public Optional<StoredResult> result(String token) { return Optional.ofNullable(results.get(token)); }
        @Override public void saveResult(String token, StoredResult result) { results.put(token, result); }
        @Override public void saveLocked(String token, StoredDraft draft, String owner) {
            if (!owner.equals(locks.get(token))) throw new IllegalStateException("lock lost");
            drafts.put(token, draft);
        }
        @Override public String tryLock(String token) {
            String owner = UUID.randomUUID().toString();
            return locks.putIfAbsent(token, owner) == null ? owner : null;
        }
        @Override public void unlock(String token, String owner) { locks.remove(token, owner); }
    }
}
