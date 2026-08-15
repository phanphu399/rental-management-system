package com.rental.metering;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import com.rental.AbstractIntegrationTest;
import com.rental.metering.api.CreateMeterReadingRequest;
import com.rental.metering.application.MeterReadingService;
import com.rental.metering.application.MeterService;
import com.rental.metering.api.ReplaceMeterRequest;
import com.rental.metering.domain.ReadingSource;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Phase 4 concurrency (spec section 22): the DB unique index
 * (meter_id, billing_period) guarantees exactly one concurrent reading per
 * period; the pessimistic lock (findByIdForUpdate) on meter replacement
 * guarantees exactly one replacement (the loser sees METER_NOT_ACTIVE). Both
 * classes are deliberately NOT @Transactional so each thread commits its own
 * transaction.
 */
class MeteringConcurrencyIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MeterReadingService readingService;

    @Autowired
    MeterService meterService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private Long setupRoomAndMeter(User landlord, String serial) {
        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sky Tower', '12 Le Loi', 'Ben Nghe', 'District 1', 'Ho Chi Minh')", landlord.getId());
        Long buildingId = jdbcTemplate.queryForObject(
                "SELECT id FROM building WHERE owner_id = ?", Long.class, landlord.getId());
        jdbcTemplate.update("INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                + "VALUES (?, '101', 1, 'BEDROOM', 2500000)", buildingId);
        Long roomId = jdbcTemplate.queryForObject(
                "SELECT id FROM room WHERE building_id = ?", Long.class, buildingId);
        jdbcTemplate.update("INSERT INTO meter (room_id, meter_type, serial_number, installed_at, status, created_by) "
                + "VALUES (?, 'ELECTRICITY', ?, DATE '2026-08-01', 'ACTIVE', ?)", roomId, serial, landlord.getId());
        return jdbcTemplate.queryForObject("SELECT id FROM meter WHERE serial_number = ?", Long.class, serial);
    }

    @Test
    void onlyOneConcurrentReadingPerPeriodIsCreated() throws Exception {
        User landlord = userRepository.save(new User("conc-reading@example.com", "hash", Role.LANDLORD));
        Long meterId = setupRoomAndMeter(landlord, "CONC-EL-1001");
        CurrentUser caller = new CurrentUser(landlord.getId(), Role.LANDLORD);
        CreateMeterReadingRequest requestA = new CreateMeterReadingRequest(LocalDate.of(2026, 8, 5),
                java.time.YearMonth.of(2026, 8), new java.math.BigDecimal("100"), ReadingSource.MANUAL, null);
        CreateMeterReadingRequest requestB = new CreateMeterReadingRequest(LocalDate.of(2026, 8, 6),
                java.time.YearMonth.of(2026, 8), new java.math.BigDecimal("110"), ReadingSource.MANUAL, null);

        int workers = 2;
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        AtomicInteger created = new AtomicInteger();
        AtomicInteger conflicted = new AtomicInteger();

        for (CreateMeterReadingRequest request : java.util.List.of(requestA, requestB)) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    readingService.create(caller, meterId, request);
                    created.incrementAndGet();
                } catch (Exception e) {
                    conflicted.incrementAndGet();
                }
                return null;
            });
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(created.get()).isEqualTo(1);
        assertThat(conflicted.get()).isEqualTo(1);
        Integer total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM meter_reading WHERE meter_id = ?", Integer.class, meterId);
        assertThat(total).isEqualTo(1);
    }

    @Test
    void onlyOneConcurrentReplacementSucceeds() throws Exception {
        User landlord = userRepository.save(new User("conc-replace@example.com", "hash", Role.LANDLORD));
        Long meterId = setupRoomAndMeter(landlord, "CONC-EL-2001");
        jdbcTemplate.update("INSERT INTO meter_reading (meter_id, reading_date, billing_period, value, "
                + "previous_value, source, status, recorded_by) VALUES (?, DATE '2026-07-05', "
                + "DATE '2026-07-01', 900, 0, 'MANUAL', 'FINAL', ?)", meterId, landlord.getId());
        CurrentUser caller = new CurrentUser(landlord.getId(), Role.LANDLORD);

        int workers = 2;
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        AtomicInteger replaced = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        for (int i = 0; i < workers; i++) {
            ReplaceMeterRequest request = new ReplaceMeterRequest(LocalDate.of(2026, 8, 31),
                    new java.math.BigDecimal("1150"), ReadingSource.MANUAL, "CONC-EL-2002",
                    LocalDate.of(2026, 8, 31), null, null, null);
            pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    meterService.replace(caller, meterId, request);
                    replaced.incrementAndGet();
                } catch (Exception e) {
                    failed.incrementAndGet();
                }
                return null;
            });
        }

        assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(replaced.get()).isEqualTo(1);
        assertThat(failed.get()).isEqualTo(1);
        Integer active = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM meter WHERE room_id = (SELECT room_id FROM meter WHERE id = ?) "
                        + "AND meter_type = 'ELECTRICITY' AND status = 'ACTIVE'", Integer.class, meterId);
        assertThat(active).isEqualTo(1);
    }
}
