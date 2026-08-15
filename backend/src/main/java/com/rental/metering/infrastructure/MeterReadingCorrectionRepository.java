package com.rental.metering.infrastructure;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.metering.domain.MeterReadingCorrection;

/**
 * Append-only correction ledger. Read in id (creation) order to reconstruct the
 * original -> corrected chain for a reading.
 */
public interface MeterReadingCorrectionRepository extends JpaRepository<MeterReadingCorrection, Long> {

    List<MeterReadingCorrection> findByReadingIdOrderByIdAsc(Long readingId);
}
