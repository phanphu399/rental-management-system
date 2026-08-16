package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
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
 * Phase 5 DB backstop (spec sections 19/22): the partial unique index
 * uq_invoice_contract_period (one non-cancelled invoice per contract/period,
 * with cancellation freeing the slot), CHECK constraints (billing_period = first
 * day, status/line_type whitelists, non-negative totals/rates), the utility_rate
 * unique (building, type, effective_from), FK enforcement, and ON DELETE CASCADE
 * from invoice to line items. PostgreSQL aborts a transaction on a constraint
 * violation, so each test method triggers at most ONE violating statement.
 */
@Transactional
class BillingDatabaseConstraintTest extends AbstractIntegrationTest {

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    UserRepository userRepository;

    private Long[] setup(User landlord) {
        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sky Tower', '12 Le Loi', 'Ben Nghe', 'District 1', 'Ho Chi Minh')", landlord.getId());
        Long buildingId = jdbcTemplate.queryForObject(
                "SELECT id FROM building WHERE owner_id = ?", Long.class, landlord.getId());
        jdbcTemplate.update("INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                + "VALUES (?, '101', 1, 'BEDROOM', 2500000)", buildingId);
        Long roomId = jdbcTemplate.queryForObject(
                "SELECT id FROM room WHERE building_id = ?", Long.class, buildingId);
        jdbcTemplate.update("INSERT INTO contract (room_id, start_date, end_date, rent_amount, payment_day, created_by) "
                + "VALUES (?, DATE '2026-08-01', DATE '2026-08-31', 2500000, 5, ?)", roomId, landlord.getId());
        Long contractId = jdbcTemplate.queryForObject(
                "SELECT id FROM contract WHERE room_id = ?", Long.class, roomId);
        return new Long[] { buildingId, roomId, contractId };
    }

    private void insertInvoice(Long contractId, Long roomId, Long landlordId, String status, String period) {
        jdbcTemplate.update("INSERT INTO invoice (contract_id, room_id, billing_period, issue_date, due_date, "
                + "status, subtotal, total, created_by) VALUES (?, ?, DATE '" + period + "', DATE '" + period
                + "', DATE '" + period + "', ?, 100, 100, ?)", contractId, roomId, status, landlordId);
    }

    @Test
    void databaseRejectsSecondNonCancelledInvoiceForSamePeriod() {
        User landlord = userRepository.save(new User("db-inv-unique@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-01");
        assertThatThrownBy(() -> insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-01"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cancelledAndReplacementCanCoexistButNotTwoNonCancelled() {
        User landlord = userRepository.save(new User("db-inv-replace@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        insertInvoice(ids[2], ids[1], landlord.getId(), "CANCELLED", "2026-08-01");
        insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-01");
        assertThatThrownBy(() -> insertInvoice(ids[2], ids[1], landlord.getId(), "ISSUED", "2026-08-01"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cancellingExistingInvoiceFreesTheSlotForReplacement() {
        User landlord = userRepository.save(new User("db-inv-free@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-01");
        jdbcTemplate.update("UPDATE invoice SET status = 'CANCELLED' WHERE contract_id = ?", ids[2]);
        insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-01");
    }

    @Test
    void databaseRejectsBillingPeriodNotFirstOfMonth() {
        User landlord = userRepository.save(new User("db-inv-period@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        assertThatThrownBy(() -> insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-15"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsUnknownStatus() {
        User landlord = userRepository.save(new User("db-inv-status@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        // 'SENT' is not in the (Phase 6 widened) status whitelist.
        assertThatThrownBy(() -> insertInvoice(ids[2], ids[1], landlord.getId(), "SENT", "2026-08-01"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsPaidStatusWithoutPaidAmount() {
        User landlord = userRepository.save(new User("db-inv-paid@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        // Phase 6: PAID requires paid_amount > 0 (ck_invoice_paid_status).
        assertThatThrownBy(() -> insertInvoice(ids[2], ids[1], landlord.getId(), "PAID", "2026-08-01"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsPaidAmountExceedingTotal() {
        User landlord = userRepository.save(new User("db-inv-over@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        insertInvoice(ids[2], ids[1], landlord.getId(), "ISSUED", "2026-08-01");
        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE invoice SET paid_amount = 200 WHERE contract_id = ?",
                ids[2]))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsNegativeSubtotal() {
        User landlord = userRepository.save(new User("db-inv-neg@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO invoice (contract_id, room_id, billing_period, issue_date, due_date, subtotal, total, "
                        + "created_by) VALUES (?, ?, DATE '2026-08-01', DATE '2026-08-01', DATE '2026-08-01', -1, 100, ?)",
                ids[2], ids[1], landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void utilityRateUniquePerBuildingTypeAndEffectiveFrom() {
        User landlord = userRepository.save(new User("db-rate-unique@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        jdbcTemplate.update("INSERT INTO utility_rate (building_id, meter_type, rate, effective_from, created_by) "
                + "VALUES (?, 'ELECTRICITY', 3500, DATE '2026-08-01', ?)", ids[0], landlord.getId());
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO utility_rate (building_id, meter_type, rate, effective_from, created_by) "
                        + "VALUES (?, 'ELECTRICITY', 4000, DATE '2026-08-01', ?)", ids[0], landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsNegativeRate() {
        User landlord = userRepository.save(new User("db-rate-neg@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO utility_rate (building_id, meter_type, rate, effective_from, created_by) "
                        + "VALUES (?, 'ELECTRICITY', -1, DATE '2026-08-01', ?)", ids[0], landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsNonFirstDayEffectiveFrom() {
        User landlord = userRepository.save(new User("db-rate-day@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO utility_rate (building_id, meter_type, rate, effective_from, created_by) "
                        + "VALUES (?, 'ELECTRICITY', 3500, DATE '2026-08-15', ?)", ids[0], landlord.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsUnknownLineType() {
        User landlord = userRepository.save(new User("db-line-type@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-01");
        Long invoiceId = jdbcTemplate.queryForObject(
                "SELECT id FROM invoice WHERE contract_id = ?", Long.class, ids[2]);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO invoice_line_item (invoice_id, line_type, amount) VALUES (?, 'PENALTY', 100)",
                invoiceId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void lineItemRequiresExistingInvoice() {
        User landlord = userRepository.save(new User("db-line-fk@example.com", "hash", Role.LANDLORD));
        setup(landlord);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO invoice_line_item (invoice_id, line_type, amount) VALUES (999999, 'OTHER', 100)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void lineItemsCascadeDeleteWithInvoice() {
        User landlord = userRepository.save(new User("db-line-cascade@example.com", "hash", Role.LANDLORD));
        Long[] ids = setup(landlord);
        insertInvoice(ids[2], ids[1], landlord.getId(), "DRAFT", "2026-08-01");
        Long invoiceId = jdbcTemplate.queryForObject(
                "SELECT id FROM invoice WHERE contract_id = ?", Long.class, ids[2]);
        jdbcTemplate.update("INSERT INTO invoice_line_item (invoice_id, line_type, amount) "
                + "VALUES (?, 'OTHER', 100)", invoiceId);
        jdbcTemplate.update("DELETE FROM invoice WHERE id = ?", invoiceId);
        Integer remaining = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_line_item WHERE invoice_id = ?", Integer.class, invoiceId);
        assertThat(remaining).isEqualTo(0);
    }
}