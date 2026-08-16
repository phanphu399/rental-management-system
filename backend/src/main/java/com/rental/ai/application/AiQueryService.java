package com.rental.ai.application;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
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
import com.rental.reporting.application.OccupancyReportService;
import com.rental.reporting.application.RevenueReportService;
import com.rental.room.api.RoomResponse;
import com.rental.room.application.RoomService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

/**
 * Executes a recognized AI intent against the authoritative read services
 * (Phase 9). Role capability is enforced via {@link IntentCatalog}; ownership
 * and tenant-scope checks live inside the reused services. No mutations, no
 * repositories, no SQL, no audit of AI queries.
 */
@Service
public class AiQueryService {

    private final NaturalLanguageInterpreterPort interpreter;
    private final NaturalLanguageExplainerPort explainer;
    private final IntentCatalog intentCatalog;
    private final RevenueReportService revenueReportService;
    private final OccupancyReportService occupancyReportService;
    private final DebtService debtService;
    private final ContractService contractService;
    private final RoomService roomService;
    private final ConsumptionAnalyzerPort consumptionAnalyzer;
    private final AnomalyDetectorPort anomalyDetector;

    public AiQueryService(NaturalLanguageInterpreterPort interpreter, NaturalLanguageExplainerPort explainer,
            IntentCatalog intentCatalog, RevenueReportService revenueReportService,
            OccupancyReportService occupancyReportService, DebtService debtService, ContractService contractService,
            RoomService roomService, ConsumptionAnalyzerPort consumptionAnalyzer,
            AnomalyDetectorPort anomalyDetector) {
        this.interpreter = interpreter;
        this.explainer = explainer;
        this.intentCatalog = intentCatalog;
        this.revenueReportService = revenueReportService;
        this.occupancyReportService = occupancyReportService;
        this.debtService = debtService;
        this.contractService = contractService;
        this.roomService = roomService;
        this.consumptionAnalyzer = consumptionAnalyzer;
        this.anomalyDetector = anomalyDetector;
    }

    public AiQueryResponse execute(CurrentUser caller, AiQueryRequest request) {
        Interpretation interpretation = interpreter.interpret(request.message());
        if (interpretation instanceof Interpretation.Unsupported) {
            throw new AiIntentUnsupportedException();
        }
        if (interpretation instanceof Interpretation.NeedsClarification clarification) {
            throw new AiNeedClarificationException(clarification.message());
        }
        Interpretation.Recognized recognized = (Interpretation.Recognized) interpretation;
        Intent intent = recognized.intent();
        if (!intentCatalog.supports(caller.role(), intent)) {
            throw new AccessDeniedException("Intent is not allowed for this role");
        }
        Object data = executeIntent(caller, intent, recognized.params());
        String answer = explainer.explain(intent, data);
        return new AiQueryResponse(intent, answer, data, true, false);
    }

    private Object executeIntent(CurrentUser caller, Intent intent, IntentParams params) {
        return switch (intent) {
            case ROOM_DEBTORS -> debtors(caller, params);
            case BUILDING_REVENUE -> revenue(caller, params);
            case OCCUPANCY -> occupancy(caller, params);
            case ROOM_CONSUMPTION -> consumption(caller, params);
            case CONSUMPTION_ANOMALY -> anomalies(caller, params);
        };
    }

    private Object debtors(CurrentUser caller, IntentParams params) {
        List<DebtContractResponse> debt;
        if (caller.role() == Role.TENANT) {
            debt = debtService.me(caller);
        } else if (params.buildingId() != null) {
            debt = debtService.getByBuilding(caller, params.buildingId());
        } else {
            debt = debtService.list(caller);
        }
        Map<Long, Long> contractRoom = new HashMap<>();
        Map<Long, String> roomCode = new HashMap<>();
        for (ContractResponse contract : contractService.list(caller,
                new ContractListQuery(null, params.buildingId(), null, null, null, null), Pageable.unpaged())) {
            contractRoom.put(contract.id(), contract.roomId());
        }
        if (caller.role() != Role.TENANT && params.buildingId() != null) {
            for (RoomResponse room : roomService.list(caller, params.buildingId(), Pageable.unpaged())) {
                roomCode.put(room.id(), room.roomCode());
            }
        }
        List<DebtorRowResponse> rows = new ArrayList<>();
        for (DebtContractResponse item : debt) {
            Long roomId = contractRoom.get(item.contractId());
            rows.add(new DebtorRowResponse(item.contractId(), roomId,
                    roomId != null ? roomCode.get(roomId) : null, item.totalOutstanding(), item.overdueAmount(),
                    item.invoices().size()));
        }
        return rows;
    }

    private Object revenue(CurrentUser caller, IntentParams params) {
        if (params.buildingId() == null) {
            throw new AiNeedClarificationException(
                    "Vui lòng cho biết tòa nhà cần xem doanh thu (ví dụ: tòa nhà 1).");
        }
        return revenueReportService.revenue(caller, params.buildingId(), params.from(), params.to(),
                PageRequest.of(0, 100)).getContent();
    }

    private Object occupancy(CurrentUser caller, IntentParams params) {
        if (params.buildingId() == null) {
            throw new AiNeedClarificationException(
                    "Vui lòng cho biết tòa nhà cần xem tỷ lệ lấp đầy (ví dụ: tòa nhà 1).");
        }
        return occupancyReportService.occupancy(caller, params.buildingId(), params.from(), params.to(),
                PageRequest.of(0, 100)).getContent();
    }

    private Object consumption(CurrentUser caller, IntentParams params) {
        if (params.roomId() != null) {
            return List.of(consumptionAnalyzer.analyzeRoom(caller, params.roomId(), params.from(), params.to(),
                    params.meterType()));
        }
        if (caller.role() == Role.TENANT) {
            Long roomId = resolveTenantRoom(caller);
            if (roomId == null) {
                return List.of();
            }
            return List.of(consumptionAnalyzer.analyzeRoom(caller, roomId, params.from(), params.to(),
                    params.meterType()));
        }
        if (params.buildingId() != null) {
            return consumptionAnalyzer.analyzeBuilding(caller, params.buildingId(), params.from(), params.to(),
                    params.meterType());
        }
        throw new AiNeedClarificationException("Vui lòng cho biết phòng hoặc tòa nhà cần xem tiêu thụ.");
    }

    private Object anomalies(CurrentUser caller, IntentParams params) {
        if (params.roomId() != null) {
            return anomalyDetector.detectRoom(caller, params.roomId(), params.period(), params.meterType());
        }
        if (caller.role() == Role.TENANT) {
            Long roomId = resolveTenantRoom(caller);
            if (roomId == null) {
                return List.of();
            }
            return anomalyDetector.detectRoom(caller, roomId, params.period(), params.meterType());
        }
        if (params.buildingId() != null) {
            return anomalyDetector.detectBuilding(caller, params.buildingId(), params.period(), params.meterType());
        }
        throw new AiNeedClarificationException(
                "Vui lòng cho biết phòng hoặc tòa nhà cần kiểm tra bất thường tiêu thụ.");
    }

    private Long resolveTenantRoom(CurrentUser caller) {
        List<ContractResponse> contracts = contractService.list(caller,
                new ContractListQuery(null, null, null, ContractStatus.ACTIVE, null, null), Pageable.unpaged())
                .getContent();
        List<Long> roomIds = contracts.stream().map(ContractResponse::roomId).distinct().toList();
        if (roomIds.size() == 1) {
            return roomIds.get(0);
        }
        if (roomIds.isEmpty()) {
            return null;
        }
        throw new AiNeedClarificationException(
                "Bạn có nhiều phòng đang thuê. Vui lòng cho biết phòng cần xem (ví dụ: phòng 101).");
    }
}