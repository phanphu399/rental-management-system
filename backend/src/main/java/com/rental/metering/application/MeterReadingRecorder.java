package com.rental.metering.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import org.springframework.stereotype.Component;
import com.rental.common.error.DuplicateFinalReadingException;
import com.rental.common.error.MeterReadingDecreaseException;
import com.rental.common.error.ReadingPeriodInvalidException;
import com.rental.contract.infrastructure.ContractRepository;
import com.rental.metering.domain.Meter;
import com.rental.metering.domain.MeterReading;
import com.rental.metering.domain.MeteringRules;
import com.rental.metering.domain.ReadingSource;
import com.rental.metering.infrastructure.MeterReadingRepository;

/**
 * Shared reading-recording rules used by normal recording and by meter
 * create/replace baselines (spec sections 9/19, ADR-0008). Validates the
 * reading-date window, the unique (meter, period) key, and the per-meter
 * monotonic chain in both directions; computes the previousValue snapshot and
 * the stored billing eligibility. The DB unique index and CHECK constraints are
 * the concurrency backstop.
 */
@Component
public class MeterReadingRecorder {

    private final MeterReadingRepository readingRepository;
    private final ContractRepository contractRepository;

    public MeterReadingRecorder(MeterReadingRepository readingRepository,
            ContractRepository contractRepository) {
        this.readingRepository = readingRepository;
        this.contractRepository = contractRepository;
    }

    /**
     * Validates and persists a reading. When finalizeDirectly is true (initial
     * and closing readings), the reading is created FINAL without an interim
     * DRAFT state.
     */
    public MeterReading record(Meter meter, LocalDate readingDate, YearMonth billingPeriod, BigDecimal value,
            ReadingSource source, String note, Long recordedBy, boolean finalizeDirectly) {
        if (!MeteringRules.isReadingDateInWindow(readingDate, billingPeriod)) {
            throw new ReadingPeriodInvalidException();
        }
        if (readingRepository.existsByMeterIdAndBillingPeriod(meter.getId(), billingPeriod)) {
            throw new DuplicateFinalReadingException();
        }
        BigDecimal previous = readingRepository
                .findTopByMeterIdAndBillingPeriodBeforeOrderByBillingPeriodDesc(meter.getId(), billingPeriod)
                .map(MeterReading::getValue).orElse(BigDecimal.ZERO);
        if (!MeteringRules.isMonotonic(value, previous)) {
            throw new MeterReadingDecreaseException();
        }
        Optional<MeterReading> next = readingRepository
                .findTopByMeterIdAndBillingPeriodAfterOrderByBillingPeriodAsc(meter.getId(), billingPeriod);
        if (next.isPresent() && value.compareTo(next.get().getValue()) > 0) {
            throw new MeterReadingDecreaseException();
        }
        boolean eligible = contractRepository.existsBillableContractForPeriod(meter.getRoomId(),
                billingPeriod.atDay(1), billingPeriod.atEndOfMonth());
        MeterReading reading = new MeterReading(meter.getId(), readingDate, billingPeriod, value, previous,
                source, eligible, note, recordedBy);
        if (finalizeDirectly) {
            reading.finalize();
        }
        return readingRepository.saveAndFlush(reading);
    }
}
