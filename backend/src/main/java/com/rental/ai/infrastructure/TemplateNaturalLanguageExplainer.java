package com.rental.ai.infrastructure;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import com.rental.ai.api.AnomalyResponse;
import com.rental.ai.api.ConsumptionAnalysisResponse;
import com.rental.ai.api.DebtorRowResponse;
import com.rental.ai.domain.Intent;
import com.rental.ai.domain.NaturalLanguageExplainerPort;
import com.rental.reporting.api.OccupancyReportResponse;
import com.rental.reporting.api.RevenueReportResponse;

/**
 * Template-based explainer (Phase 9). Builds human-readable Vietnamese answers
 * from the deterministic execution results. No model output is ever persisted
 * or logged.
 */
@Component
public class TemplateNaturalLanguageExplainer implements NaturalLanguageExplainerPort {

    @Override
    public String explain(Intent intent, Object data) {
        return switch (intent) {
            case ROOM_DEBTORS -> debtors(data);
            case BUILDING_REVENUE -> revenue(data);
            case OCCUPANCY -> occupancy(data);
            case ROOM_CONSUMPTION -> consumption(data);
            case CONSUMPTION_ANOMALY -> anomalies(data);
        };
    }

    private String debtors(Object data) {
        if (!(data instanceof List<?> rows) || rows.isEmpty()) {
            return "Không có khoản nợ nào.";
        }
        if (rows.stream().allMatch(anomalies -> anomalies instanceof DebtorRowResponse)) {
            List<DebtorRowResponse> list = rows.stream().map(row -> (DebtorRowResponse) row).toList();
            BigDecimal total = list.stream().map(DebtorRowResponse::totalOutstanding)
                    .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal overdue = list.stream().map(DebtorRowResponse::overdueAmount)
                    .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
            return String.format("Có %d hợp đồng còn công nợ. Tổng còn nợ: %s VND; quá hạn: %s VND.",
                    list.size(), money(total), money(overdue));
        }
        return "Không có khoản nợ nào.";
    }

    private String revenue(Object data) {
        if (!(data instanceof List<?> rows) || rows.isEmpty()) {
            return "Không có dữ liệu doanh thu trong khoảng thời gian này.";
        }
        if (rows.stream().allMatch(row -> row instanceof RevenueReportResponse)) {
            List<RevenueReportResponse> list = rows.stream().map(row -> (RevenueReportResponse) row).toList();
            BigDecimal invoiced = list.stream().map(RevenueReportResponse::totalInvoiced)
                    .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal collected = list.stream().map(RevenueReportResponse::totalCollected)
                    .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
            String from = list.get(0).billingPeriod().toString();
            String to = list.get(list.size() - 1).billingPeriod().toString();
            return String.format("Tổng doanh thu ghi nhận từ %s đến %s: %s VND; đã thu: %s VND.", from, to,
                    money(invoiced), money(collected));
        }
        return "Không có dữ liệu doanh thu.";
    }

    private String occupancy(Object data) {
        if (!(data instanceof List<?> rows) || rows.isEmpty()) {
            return "Không có dữ liệu tỷ lệ lấp đầy.";
        }
        if (rows.stream().allMatch(row -> row instanceof OccupancyReportResponse)) {
            List<OccupancyReportResponse> list = rows.stream().map(row -> (OccupancyReportResponse) row).toList();
            OccupancyReportResponse last = list.get(list.size() - 1);
            BigDecimal pct = last.occupancyRate().movePointRight(2).setScale(1, RoundingMode.HALF_UP);
            return String.format("Tỷ lệ lấp đầy tháng %s: %s%% (%d/%d phòng).", last.billingPeriod(),
                    pct.toPlainString(), last.occupiedRooms(), last.totalRooms());
        }
        return "Không có dữ liệu tỷ lệ lấp đầy.";
    }

    private String consumption(Object data) {
        if (!(data instanceof List<?> rows) || rows.isEmpty()) {
            return "Không có chỉ số tiêu thụ trong khoảng thời gian này.";
        }
        if (rows.stream().allMatch(row -> row instanceof ConsumptionAnalysisResponse)) {
            List<ConsumptionAnalysisResponse> list = rows.stream()
                    .map(row -> (ConsumptionAnalysisResponse) row).toList();
            String joined = list.stream().map(row -> {
                String room = row.roomCode() != null ? "Phòng " + row.roomCode() : "Phòng id " + row.roomId();
                return room + ": " + row.totalConsumption() + " đơn vị (" + row.readingCount() + " kỳ)";
            }).collect(Collectors.joining("; "));
            return "Tổng tiêu thụ: " + joined + ".";
        }
        return "Không có chỉ số tiêu thụ.";
    }

    private String anomalies(Object data) {
        if (!(data instanceof List<?> rows) || rows.isEmpty()) {
            return "Không phát hiện bất thường tiêu thụ trong kỳ này.";
        }
        if (rows.stream().allMatch(row -> row instanceof AnomalyResponse)) {
            List<AnomalyResponse> list = rows.stream().map(row -> (AnomalyResponse) row).toList();
            String joined = list.stream().map(row -> {
                String room = row.roomCode() != null ? "Phòng " + row.roomCode() : "Phòng id " + row.roomId();
                return room + ": " + row.consumption() + " so với trung bình " + row.baselineAverage()
                        + " (tỷ lệ " + row.ratio().stripTrailingZeros().toPlainString() + ")";
            }).collect(Collectors.joining("; "));
            return "Phát hiện " + list.size() + " bất thường: " + joined
                    + ". Đây chỉ là gợi ý, không phải chỉ số thanh toán.";
        }
        return "Không phát hiện bất thường tiêu thụ.";
    }

    private String money(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}