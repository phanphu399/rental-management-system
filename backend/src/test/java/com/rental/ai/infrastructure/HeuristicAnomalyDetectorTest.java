package com.rental.ai.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.rental.ai.api.AnomalyResponse;
import com.rental.room.api.RoomResponse;
import com.rental.room.application.RoomService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;

class HeuristicAnomalyDetectorTest {

    private final MeterReadingAggregator aggregator = mock(MeterReadingAggregator.class);
    private final RoomService roomService = mock(RoomService.class);
    private final HeuristicAnomalyDetector detector = new HeuristicAnomalyDetector(aggregator, roomService);

    private final CurrentUser landlord = new CurrentUser(1L, Role.LANDLORD);
    private final YearMonth period = YearMonth.of(2025, 3);

    @Test
    void flagsRoomWhenConsumptionExceedsTrailingAverage() {
        stubBaseline(100);
        when(aggregator.sumConsumption(eq(landlord), eq(1L), eq(period), eq(period), isNull()))
                .thenReturn(new BigDecimal("300"));
        when(roomService.get(landlord, 1L))
                .thenReturn(new RoomResponse(1L, 5L, "A101", 1, null, null, "1000", true, true, true, null,
                        false, null, Instant.now(), Instant.now()));

        List<AnomalyResponse> result = detector.detectRoom(landlord, 1L, period, null);

        assertThat(result).hasSize(1);
        AnomalyResponse anomaly = result.get(0);
        assertThat(anomaly.isSuggestion()).isTrue();
        assertThat(anomaly.confidence()).isEqualTo("HIGH");
        assertThat(anomaly.roomCode()).isEqualTo("A101");
        assertThat(anomaly.ratio()).isEqualByComparingTo("3.0000");
    }

    @Test
    void doesNotFlagWhenBelowThreshold() {
        stubBaseline(100);
        when(aggregator.sumConsumption(eq(landlord), eq(1L), eq(period), eq(period), isNull()))
                .thenReturn(new BigDecimal("120"));

        assertThat(detector.detectRoom(landlord, 1L, period, null)).isEmpty();
    }

    @Test
    void returnsEmptyWhenBaselineIsZero() {
        stubBaseline(0);
        when(aggregator.sumConsumption(eq(landlord), eq(1L), eq(period), eq(period), isNull()))
                .thenReturn(new BigDecimal("300"));

        assertThat(detector.detectRoom(landlord, 1L, period, null)).isEmpty();
    }

    @Test
    void mediumConfidenceBetweenOnePointFiveAndTwo() {
        stubBaseline(100);
        when(aggregator.sumConsumption(eq(landlord), eq(1L), eq(period), eq(period), isNull()))
                .thenReturn(new BigDecimal("160"));
        when(roomService.get(landlord, 1L))
                .thenReturn(new RoomResponse(1L, 5L, "A101", 1, null, null, "1000", true, true, true, null,
                        false, null, Instant.now(), Instant.now()));

        List<AnomalyResponse> result = detector.detectRoom(landlord, 1L, period, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).confidence()).isEqualTo("MEDIUM");
    }

    private void stubBaseline(int monthlyValue) {
        when(aggregator.sumConsumption(eq(landlord), eq(1L), eq(period.minusMonths(1)),
                eq(period.minusMonths(1)), isNull())).thenReturn(BigDecimal.valueOf(monthlyValue));
        when(aggregator.sumConsumption(eq(landlord), eq(1L), eq(period.minusMonths(2)),
                eq(period.minusMonths(2)), isNull())).thenReturn(BigDecimal.valueOf(monthlyValue));
        when(aggregator.sumConsumption(eq(landlord), eq(1L), eq(period.minusMonths(3)),
                eq(period.minusMonths(3)), isNull())).thenReturn(BigDecimal.valueOf(monthlyValue));
    }
}