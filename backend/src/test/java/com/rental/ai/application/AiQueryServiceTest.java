package com.rental.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import com.rental.ai.api.AiQueryRequest;
import com.rental.ai.api.AiQueryResponse;
import com.rental.ai.api.DebtorRowResponse;
import com.rental.ai.domain.AnomalyDetectorPort;
import com.rental.ai.domain.ConsumptionAnalyzerPort;
import com.rental.ai.domain.Intent;
import com.rental.ai.domain.IntentParams;
import com.rental.ai.domain.Interpretation;
import com.rental.ai.domain.NaturalLanguageExplainerPort;
import com.rental.ai.domain.NaturalLanguageInterpreterPort;
import com.rental.contract.api.ContractResponse;
import com.rental.contract.application.ContractListQuery;
import com.rental.contract.application.ContractService;
import com.rental.contract.domain.ContractStatus;
import com.rental.payment.api.DebtContractResponse;
import com.rental.payment.application.DebtService;
import com.rental.reporting.api.RevenueReportResponse;
import com.rental.reporting.application.OccupancyReportService;
import com.rental.reporting.application.RevenueReportService;
import com.rental.room.application.RoomService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

class AiQueryServiceTest {

    private final NaturalLanguageInterpreterPort interpreter = mock(NaturalLanguageInterpreterPort.class);
    private final NaturalLanguageExplainerPort explainer = mock(NaturalLanguageExplainerPort.class);
    private final IntentCatalog intentCatalog = new IntentCatalog();
    private final RevenueReportService revenueReportService = mock(RevenueReportService.class);
    private final OccupancyReportService occupancyReportService = mock(OccupancyReportService.class);
    private final DebtService debtService = mock(DebtService.class);
    private final ContractService contractService = mock(ContractService.class);
    private final RoomService roomService = mock(RoomService.class);
    private final ConsumptionAnalyzerPort consumptionAnalyzer = mock(ConsumptionAnalyzerPort.class);
    private final AnomalyDetectorPort anomalyDetector = mock(AnomalyDetectorPort.class);

    private final AiQueryService service = new AiQueryService(interpreter, explainer, intentCatalog,
            revenueReportService, occupancyReportService, debtService, contractService, roomService,
            consumptionAnalyzer, anomalyDetector);

    private final CurrentUser landlord = new CurrentUser(1L, Role.LANDLORD);
    private final CurrentUser tenant = new CurrentUser(9L, Role.TENANT);

    @Test
    void tenantDebtIntentReturnsEnrichedDebtorRows() {
        when(interpreter.interpret(any())).thenReturn(recognized(Intent.ROOM_DEBTORS, IntentParams.empty()));
        when(explainer.explain(eq(Intent.ROOM_DEBTORS), any())).thenReturn("answer");
        when(debtService.me(tenant)).thenReturn(
                List.of(new DebtContractResponse(11L, "1000", "500", List.of())));
        when(contractService.list(eq(tenant), any(ContractListQuery.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(contract(11L, 2L))));

        AiQueryResponse response = service.execute(tenant, new AiQueryRequest("còn nợ"));

        assertThat(response.intent()).isEqualTo(Intent.ROOM_DEBTORS);
        assertThat(response.aiGenerated()).isTrue();
        assertThat(response.needsClarification()).isFalse();
        assertThat(response.answer()).isEqualTo("answer");
        assertThat(response.data()).isInstanceOf(List.class);
        List<?> data = (List<?>) response.data();
        assertThat(data).hasSize(1);
        DebtorRowResponse row = (DebtorRowResponse) data.get(0);
        assertThat(row.contractId()).isEqualTo(11L);
        assertThat(row.roomId()).isEqualTo(2L);
    }

    @Test
    void tenantCannotAccessRevenueIntent() {
        when(interpreter.interpret(any()))
                .thenReturn(recognized(Intent.BUILDING_REVENUE, new IntentParams(1L, null, null, null, null, null)));

        assertThatThrownBy(() -> service.execute(tenant, new AiQueryRequest("doanh thu")))
                .isInstanceOf(AccessDeniedException.class);
        verify(revenueReportService, never()).revenue(any(), any(), any(), any(), any());
    }

    @Test
    void unsupportedIntentThrows() {
        when(interpreter.interpret(any())).thenReturn(new Interpretation.Unsupported());
        assertThatThrownBy(() -> service.execute(landlord, new AiQueryRequest("chào bạn")))
                .isInstanceOf(AiIntentUnsupportedException.class);
    }

    @Test
    void needsClarificationInterpretationThrows() {
        when(interpreter.interpret(any())).thenReturn(new Interpretation.NeedsClarification("ask again"));
        assertThatThrownBy(() -> service.execute(landlord, new AiQueryRequest("?")))
                .isInstanceOf(AiNeedClarificationException.class);
    }

    @Test
    void revenueWithoutBuildingAsksClarification() {
        when(interpreter.interpret(any()))
                .thenReturn(recognized(Intent.BUILDING_REVENUE, IntentParams.empty()));
        assertThatThrownBy(() -> service.execute(landlord, new AiQueryRequest("doanh thu")))
                .isInstanceOf(AiNeedClarificationException.class);
        verify(revenueReportService, never()).revenue(any(), any(), any(), any(), any());
    }

    @Test
    void landlordRevenueUsesAuthoritativeReportService() {
        YearMonth from = YearMonth.of(2025, 3);
        when(interpreter.interpret(any())).thenReturn(
                recognized(Intent.BUILDING_REVENUE, new IntentParams(5L, null, from, from, null, null)));
        when(explainer.explain(eq(Intent.BUILDING_REVENUE), any())).thenReturn("answer");
        when(revenueReportService.revenue(eq(landlord), eq(5L), eq(from), eq(from), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(new RevenueReportResponse(from, "1000", "400"))));

        AiQueryResponse response = service.execute(landlord, new AiQueryRequest("doanh thu tòa nhà 5"));

        assertThat(response.data()).isInstanceOf(List.class);
        assertThat((List<?>) response.data()).hasSize(1);
        verify(revenueReportService).revenue(eq(landlord), eq(5L), eq(from), eq(from), any(Pageable.class));
    }

    @Test
    void tenantConsumptionResolvesSingleActiveRoom() {
        when(interpreter.interpret(any())).thenReturn(recognized(Intent.ROOM_CONSUMPTION, IntentParams.empty()));
        when(explainer.explain(eq(Intent.ROOM_CONSUMPTION), any())).thenReturn("answer");
        when(contractService.list(eq(tenant), any(ContractListQuery.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(contract(11L, 9L))));
        when(consumptionAnalyzer.analyzeRoom(eq(tenant), eq(9L), any(), any(), any()))
                .thenReturn(new com.rental.ai.api.ConsumptionAnalysisResponse(9L, null,
                        YearMonth.of(2025, 3), YearMonth.of(2025, 3), "120", 1));

        AiQueryResponse response = service.execute(tenant, new AiQueryRequest("tiêu thụ điện"));

        assertThat(response.intent()).isEqualTo(Intent.ROOM_CONSUMPTION);
        List<?> data = (List<?>) response.data();
        assertThat(data).hasSize(1);
        com.rental.ai.api.ConsumptionAnalysisResponse row =
                (com.rental.ai.api.ConsumptionAnalysisResponse) data.get(0);
        assertThat(row.roomId()).isEqualTo(9L);
    }

    @Test
    void tenantWithMultipleActiveRoomsAsksClarification() {
        when(interpreter.interpret(any())).thenReturn(recognized(Intent.ROOM_CONSUMPTION, IntentParams.empty()));
        when(contractService.list(eq(tenant), any(ContractListQuery.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(contract(11L, 9L), contract(12L, 10L))));

        assertThatThrownBy(() -> service.execute(tenant, new AiQueryRequest("tiêu thụ điện")))
                .isInstanceOf(AiNeedClarificationException.class);
    }

    private Interpretation recognized(Intent intent, IntentParams params) {
        return new Interpretation.Recognized(intent, params);
    }

    private ContractResponse contract(long id, long roomId) {
        return new ContractResponse(id, roomId, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 1),
                "1000", "1000", 5, ContractStatus.ACTIVE, null, null, List.of(), Instant.now(), Instant.now());
    }
}