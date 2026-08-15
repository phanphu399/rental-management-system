package com.rental.metering;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Phase 4 DB backstop (spec sections 22/19): partial unique index for one
 * ACTIVE meter per room/type, globally unique serial, unique (meter, period)
 * reading, and CHECK constraints for value >= 0, period = first day, and the
 * reading-date window. These run against the real PostgreSQL schema.
 */
@Transactional
class MeteringDatabaseConstraintTest extends AbstractIntegrationTest {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    UserRepository userRepository;

    private Long setup(User landlord, String serial) {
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
    void databaseRejectsDuplicateSerial() {
        User landlord = userRepository.save(new User("db-serial@example.com", "hash", Role.LANDLORD));
        setup(landlord, "DB-EL-1001");
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO meter (room_id, meter_type, serial_number, installed_at, status, created_by) "
                        + "VALUES ((SELECT room_id FROM meter WHERE serial_number = 'DB-EL-1001'), "
                        + "'WATER', 'DB-EL-1001', DATE '2026-08-01', 'ACTIVE', ?)", landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsSecondActiveMeterSameRoomType() {
        User landlord = userRepository.save(new User("db-type@example.com", "hash", Role.LANDLORD));
        Long meterId = setup(landlord, "DB-EL-2001");
        Long roomId = jdbcTemplate.queryForObject("SELECT room_id FROM meter WHERE id = ?", Long.class, meterId);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO meter (room_id, meter_type, serial_number, installed_at, status, created_by) "
                        + "VALUES (?, 'ELECTRICITY', 'DB-EL-2002', DATE '2026-08-01', 'ACTIVE', ?)",
                roomId, landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsDuplicateReadingPeriod() {
        User landlord = userRepository.save(new User("db-dup-reading@example.com", "hash", Role.LANDLORD));
        Long meterId = setup(landlord, "DB-EL-3001");
        jdbcTemplate.update("INSERT INTO meter_reading (meter_id, reading_date, billing_period, value, "
                + "previous_value, source, status, recorded_by) VALUES (?, DATE '2026-08-05', "
                + "DATE '2026-08-01', 100, 0, 'MANUAL', 'DRAFT', ?)", meterId, landlord.getId());
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO meter_reading (meter_id, reading_date, billing_period, value, "
                        + "previous_value, source, status, recorded_by) VALUES (?, DATE '2026-08-06', "
                        + "DATE '2026-08-01', 110, 0, 'MANUAL', 'DRAFT', ?)",
                meterId, landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsNegativeReadingValue() {
        User landlord = userRepository.save(new User("db-negative@example.com", "hash", Role.LANDLORD));
        Long meterId = setup(landlord, "DB-EL-4001");
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO meter_reading (meter_id, reading_date, billing_period, value, "
                        + "previous_value, source, status, recorded_by) VALUES (?, DATE '2026-08-05', "
                        + "DATE '2026-08-01', -1, 0, 'MANUAL', 'DRAFT', ?)",
                meterId, landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsBillingPeriodNotFirstOfMonth() {
        User landlord = userRepository.save(new User("db-period@example.com", "hash", Role.LANDLORD));
        Long meterId = setup(landlord, "DB-EL-5001");
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO meter_reading (meter_id, reading_date, billing_period, value, "
                        + "previous_value, source, status, recorded_by) VALUES (?, DATE '2026-08-15', "
                        + "DATE '2026-08-15', 100, 0, 'MANUAL', 'DRAFT', ?)",
                meterId, landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsReadingOutsideWindow() {
        User landlord = userRepository.save(new User("db-window@example.com", "hash", Role.LANDLORD));
        Long meterId = setup(landlord, "DB-EL-6001");
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO meter_reading (meter_id, reading_date, billing_period, value, "
                        + "previous_value, source, status, recorded_by) VALUES (?, DATE '2026-11-01', "
                        + "DATE '2026-08-01', 100, 0, 'MANUAL', 'DRAFT', ?)",
                meterId, landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
