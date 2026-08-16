package com.rental.ai.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.rental.ai.api.AnomalyResponse;
import com.rental.ai.api.ConsumptionAnalysisResponse;
import com.rental.ai.api.DebtorRowResponse;
import com.rental.ai.domain.Intent;
import com.rental.reporting.api.OccupancyReportResponse;
import com.rental.reporting.api.RevenueReportResponse;

class TemplateNaturalLanguageExplainerTest {

    private final TemplateNaturalLanguageExplainer explainer = new TemplateNaturalLanguageExplainer();

    @Test
    void debtorsAnswerSummarizesOutstandingAndOverdue() {
        String answer = explainer.explain(Intent.ROOM_DEBTORS,
                List.of(new DebtorRowResponse(1L, 1L, "A101", "1000", "500", 2),
                        new DebtorRowResponse(2L, 2L, "A102", "2000", "0", 1)));
        assertThat(answer).contains("2 hợp đồng còn công nợ");
        assertThat(answer).contains("Tổng còn nợ: 3000 VND");
        assertThat(answer).contains("quá hạn: 500 VND");
    }

    @Test
    void debtorsAnswerHandlesEmpty() {
        assertThat(explainer.explain(Intent.ROOM_DEBTORS, List.of()))
                .isEqualTo("Không có khoản nợ nào.");
    }

    @Test
    void revenueAnswerSumsRange() {
        String answer = explainer.explain(Intent.BUILDING_REVENUE,
                List.of(new RevenueReportResponse(YearMonth.of(2025, 3), "1000", "400"),
                        new RevenueReportResponse(YearMonth.of(2025, 4), "2000", "1600")));
        assertThat(answer).contains("từ 2025-03 đến 2025-04");
        assertThat(answer).contains("3000 VND");
        assertThat(answer).contains("đã thu: 2000 VND");
    }

    @Test
    void occupancyAnswerUsesLatestMonth() {
        String answer = explainer.explain(Intent.OCCUPANCY,
                List.of(new OccupancyReportResponse(YearMonth.of(2025, 3), 5, 10, new BigDecimal("0.5000"))));
        assertThat(answer).contains("tháng 2025-03");
        assertThat(answer).contains("50.0%");
        assertThat(answer).contains("(5/10 phòng)");
    }

    @Test
    void consumptionAnswerListsRooms() {
        String answer = explainer.explain(Intent.ROOM_CONSUMPTION,
                List.of(new ConsumptionAnalysisResponse(1L, "A101", YearMonth.of(2025, 3), YearMonth.of(2025, 3),
                        "120.5", 1)));
        assertThat(answer).contains("Phòng A101: 120.5 đơn vị (1 kỳ)");
    }

    @Test
    void anomalyAnswerIsAdvisory() {
        String answer = explainer.explain(Intent.CONSUMPTION_ANOMALY,
                List.of(new AnomalyResponse(1L, "A101", YearMonth.of(2025, 3), "300", "100", new BigDecimal("3.0"),
                        "HIGH", true, "test")));
        assertThat(answer).contains("1 bất thường");
        assertThat(answer).contains("chỉ là gợi ý");
    }

    @Test
    void anomalyAnswerHandlesEmpty() {
        assertThat(explainer.explain(Intent.CONSUMPTION_ANOMALY, List.of()))
                .isEqualTo("Không phát hiện bất thường tiêu thụ trong kỳ này.");
    }
}