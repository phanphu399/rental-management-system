package com.rental.payment;

import static org.assertj.core.api.Assertions.assertThat;
import com.rental.common.error.PaymentExceedsOutstandingException;
import com.rental.payment.api.RecordPaymentRequest;
import com.rental.payment.application.PaymentService;
import com.rental.payment.domain.PaymentMethod;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Phase 6 concurrency guarantees (approved decisions): pessimistic invoice row
 * locking (ascending id order) means concurrent payments on the same invoice
 * serialize and the paid_amount counter can never exceed total or lose an
 * update; the partial unique index on (created_by, idempotency_key) means
 * concurrent same-key requests produce exactly one payment. Deliberately NOT
 * @Transactional so both threads see the real committed data.
 */
class PaymentConcurrencyIntegrationTest extends PaymentIntegrationTestBase {

    @Autowired
    PaymentService paymentService;

    private String setupIssuedInvoice(String email) throws Exception {
        User caller = userRepository.save(new User(uniqueEmail(email), "hash", Role.LANDLORD));
        String token = tokenFor(caller);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");
        long invoiceId = invoiceIdOf(generate(token, "2026-08", buildingId));
        issue(token, invoiceId);
        return contractId + "|" + caller.getId() + "|" + invoiceId;
    }

    private RecordPaymentRequest request(long contractId, String amount, UUID key) {
        return new RecordPaymentRequest(contractId, amount, PaymentMethod.CASH, LocalDate.of(2026, 8, 15),
                null, null, null, null);
    }

    @Test
    void concurrentDistinctPaymentsSerializeOnTheInvoiceRow() throws Exception {
        String[] parts = setupIssuedInvoice("pay-concurrent").split("\\|");
        long contractId = Long.parseLong(parts[0]);
        long callerId = Long.parseLong(parts[1]);
        long invoiceId = Long.parseLong(parts[2]);
        CurrentUser caller = new CurrentUser(callerId, Role.LANDLORD);

        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Void>> futures = new ArrayList<>();
        List<Integer> successes = java.util.Collections.synchronizedList(new ArrayList<>());
        List<Throwable> unexpected = java.util.Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    paymentService.record(caller, request(contractId, "1000000", null), null);
                    successes.add(1);
                } catch (PaymentExceedsOutstandingException e) {
                    // expected: the invoice only has 2500000 outstanding
                } catch (DataIntegrityViolationException e) {
                    unexpected.add(e);
                }
                return null;
            }));
        }
        ready.await();
        start.countDown();
        for (Future<Void> future : futures) {
            future.get();
        }
        executor.shutdown();

        assertThat(unexpected).isEmpty();
        // 2500000 outstanding, each payment 1000000 -> exactly 2 succeed, no lost update.
        assertThat(successes).hasSize(2);
        BigDecimal paid = jdbcTemplate.queryForObject(
                "SELECT paid_amount FROM invoice WHERE id = ?", BigDecimal.class, invoiceId);
        assertThat(paid).isEqualByComparingTo("2000000");
        Integer allocations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payment WHERE contract_id = ?", Integer.class, contractId);
        assertThat(allocations).isEqualTo(2);
    }

    @Test
    void concurrentSameIdempotencyKeyProducesExactlyOnePayment() throws Exception {
        String[] parts = setupIssuedInvoice("pay-idem-conc").split("\\|");
        long contractId = Long.parseLong(parts[0]);
        long callerId = Long.parseLong(parts[1]);
        long invoiceId = Long.parseLong(parts[2]);
        CurrentUser caller = new CurrentUser(callerId, Role.LANDLORD);
        UUID key = UUID.randomUUID();

        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Void>> futures = new ArrayList<>();
        List<Throwable> unexpected = java.util.Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    // Losers either replay the winner (200) or hit the unique
                    // index (409 CONFLICT); neither can double-allocate.
                    paymentService.record(caller, request(contractId, "1000000", key), key);
                } catch (DataIntegrityViolationException e) {
                    // idempotency backstop race
                }
                return null;
            }));
        }
        ready.await();
        start.countDown();
        for (Future<Void> future : futures) {
            future.get();
        }
        executor.shutdown();

        assertThat(unexpected).isEmpty();
        Integer payments = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM payment WHERE contract_id = ?", Integer.class, contractId);
        assertThat(payments).isEqualTo(1);
        BigDecimal paid = jdbcTemplate.queryForObject(
                "SELECT paid_amount FROM invoice WHERE id = ?", BigDecimal.class, invoiceId);
        assertThat(paid).isEqualByComparingTo("1000000");
    }
}