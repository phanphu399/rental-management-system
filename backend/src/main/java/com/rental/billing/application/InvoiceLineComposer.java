package com.rental.billing.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import com.rental.billing.domain.BillingRules;
import com.rental.billing.domain.InvoiceLineItem;
import com.rental.billing.domain.InvoiceLineType;
import com.rental.billing.infrastructure.InvoiceLineItemRepository;
import com.rental.billing.infrastructure.UtilityRateRepository;
import com.rental.common.error.BillingDataIncompleteException;
import com.rental.contract.domain.Contract;
import com.rental.maintenance.domain.MaintenanceCategory;
import com.rental.maintenance.domain.MaintenanceRequest;
import com.rental.maintenance.infrastructure.MaintenanceRequestRepository;
import com.rental.metering.domain.Meter;
import com.rental.metering.domain.MeterReading;
import com.rental.metering.domain.MeterType;
import com.rental.metering.infrastructure.MeterReadingRepository;
import com.rental.metering.infrastructure.MeterRepository;
import com.rental.room.domain.Room;

/**
 * Composes the auto-generated line items (RENT/ELECTRICITY/WATER) plus Phase 7
 * maintenance-cost OTHER lines for one contract for one billing period from
 * current authoritative data (decisions 2/9). Never invents consumption or
 * rates: a missing or DRAFT reading, or a missing rate, raises
 * {@link BillingDataIncompleteException} so the caller can block generation (or
 * regeneration) for that contract. Rent uses calendar-day proration; utilities
 * sum consumption across every meter whose installed window overlaps the
 * period (handles meter replacement mid-period). Maintenance OTHER lines are
 * additive and never block generation: every COMPLETED charge_to_tenant request
 * resolved on or before the period is composed unless a line for it already
 * exists anywhere (V18 partial unique index is the exactly-once backstop), so
 * regeneration and the completion-time reconcile can never duplicate a cost.
 */
@Component
public class InvoiceLineComposer {

    private final MeterRepository meterRepository;
    private final MeterReadingRepository meterReadingRepository;
    private final UtilityRateRepository rateRepository;
    private final MaintenanceRequestRepository maintenanceRequestRepository;
    private final InvoiceLineItemRepository lineItemRepository;

    public InvoiceLineComposer(MeterRepository meterRepository, MeterReadingRepository meterReadingRepository,
            UtilityRateRepository rateRepository, MaintenanceRequestRepository maintenanceRequestRepository,
            InvoiceLineItemRepository lineItemRepository) {
        this.meterRepository = meterRepository;
        this.meterReadingRepository = meterReadingRepository;
        this.rateRepository = rateRepository;
        this.maintenanceRequestRepository = maintenanceRequestRepository;
        this.lineItemRepository = lineItemRepository;
    }

    public List<InvoiceLineItem> compose(Contract contract, Room room, YearMonth period) {
        List<InvoiceLineItem> lines = new ArrayList<>();
        lines.add(rentLine(contract, period));
        lines.addAll(utilityLines(contract, room, period, MeterType.ELECTRICITY, "kWh"));
        lines.addAll(utilityLines(contract, room, period, MeterType.WATER, "m3"));
        lines.addAll(maintenanceLines(room, period));
        return lines;
    }

    private InvoiceLineItem rentLine(Contract contract, YearMonth period) {
        long days = BillingRules.occupiedDays(contract.getStartDate(), contract.effectiveEndDate(), period);
        BigDecimal raw = BillingRules.proratedRent(contract.getRentAmount(), days, period);
        BigDecimal amount = BillingRules.roundToNearestThousand(raw);
        BigDecimal unitPrice = raw.divide(BigDecimal.valueOf(days), BillingRules.INTERMEDIATE_SCALE,
                RoundingMode.HALF_UP);
        return new InvoiceLineItem(null, InvoiceLineType.RENT,
                "Tiền nhà " + period + " (" + days + " ngày)", BigDecimal.valueOf(days), "DAY", unitPrice, raw,
                amount, null, null, null);
    }

    private List<InvoiceLineItem> utilityLines(Contract contract, Room room, YearMonth period, MeterType type,
            String unit) {
        List<Meter> meters = meterRepository.findBillableForPeriod(room.getId(), type, period.atDay(1),
                period.atEndOfMonth());
        if (meters.isEmpty()) {
            return List.of();
        }
        List<MeterReading> readings = new ArrayList<>();
        for (Meter meter : meters) {
            MeterReading reading = meterReadingRepository.findByMeterIdAndBillingPeriod(meter.getId(), period)
                    .orElseThrow(() -> new BillingDataIncompleteException(
                            "Missing " + label(type) + " reading for meter " + meter.getSerialNumber()
                                    + " in period " + period));
            if (!reading.isFinal()) {
                throw new BillingDataIncompleteException(
                        label(type) + " reading for meter " + meter.getSerialNumber() + " in period " + period
                                + " is not final");
            }
            readings.add(reading);
        }
        var rate = rateRepository
                .findTopByBuildingIdAndMeterTypeAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        room.getBuildingId(), type, period)
                .orElseThrow(() -> new BillingDataIncompleteException(
                        "No " + label(type) + " rate for building " + room.getBuildingId() + " in period " + period));
        List<InvoiceLineItem> lines = new ArrayList<>();
        for (MeterReading reading : readings) {
            BigDecimal consumption = reading.consumption();
            BigDecimal raw = consumption.multiply(rate.getRate());
            BigDecimal amount = BillingRules.roundToNearestThousand(raw);
            lines.add(new InvoiceLineItem(null, InvoiceLineType.valueOf(type.name()),
                    label(type) + " tiêu thụ " + consumption.stripTrailingZeros().toPlainString() + " " + unit,
                    consumption, unit, rate.getRate(), raw, amount, reading.getId(), rate.getId(), null));
        }
        return lines;
    }

    /**
     * Phase 7 maintenance-cost lines (approved decisions 14/15): every
     * COMPLETED charge_to_tenant request resolved on or before the period, as
     * an OTHER line, unless a line already references the request anywhere.
     * Skipping linked requests is what makes regeneration idempotent and the
     * completion-time reconcile non-duplicating; the V18 partial unique index
     * is the concurrency backstop.
     */
    private List<InvoiceLineItem> maintenanceLines(Room room, YearMonth period) {
        List<MaintenanceRequest> resolved = maintenanceRequestRepository
                .findResolvedChargeableForRoom(room.getId(), period.atEndOfMonth());
        List<InvoiceLineItem> lines = new ArrayList<>();
        for (MaintenanceRequest request : resolved) {
            if (lineItemRepository.existsBySourceMaintenanceRequestId(request.getId())) {
                continue;
            }
            BigDecimal cost = request.getCost();
            BigDecimal amount = BillingRules.roundToNearestThousand(cost);
            lines.add(new InvoiceLineItem(null, InvoiceLineType.OTHER,
                    maintenanceDescription(request.getCategory(), YearMonth.from(request.getResolvedAt())),
                    BigDecimal.ONE, "UNIT", cost, cost, amount, null, null, request.getId()));
        }
        return lines;
    }

    public static String maintenanceDescription(MaintenanceCategory category, YearMonth month) {
        return "Sửa chữa " + maintenanceLabel(category) + " " + month;
    }

    private static String maintenanceLabel(MaintenanceCategory category) {
        return switch (category) {
            case ELECTRICAL -> "điện";
            case PLUMBING -> "nước";
            case AIR_CONDITIONING -> "điều hòa";
            case APPLIANCE -> "thiết bị";
            case STRUCTURAL -> "kết cấu";
            case OTHER -> "khác";
        };
    }

    private String label(MeterType type) {
        return type == MeterType.ELECTRICITY ? "Điện" : "Nước";
    }
}
