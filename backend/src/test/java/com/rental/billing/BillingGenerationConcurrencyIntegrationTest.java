package com.rental.billing;

import static org.assertj.core.api.Assertions.assertThat;
import com.rental.billing.api.GenerateInvoicesRequest;
import com.rental.billing.api.GenerateInvoicesResponse;
import com.rental.billing.application.InvoiceGenerationService;
import com.rental.common.error.InvoiceAlreadyExistsException;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Phase 5 concurrency guarantee (decision 6): two concurrent generation runs
 * for the same contract/period must produce exactly one non-cancelled invoice.
 * The DB partial unique index uq_invoice_contract_period is the backstop; the
 * losing transaction surfaces as {@link InvoiceAlreadyExistsException} and is
 * converted to a skip on retry. Deliberately NOT @Transactional so both threads
 * see the real committed data.
 */
class BillingGenerationConcurrencyIntegrationTest extends BillingIntegrationTestBase {

    @Autowired
    InvoiceGenerationService generationService;

    @Test
    void concurrentGenerationProducesExactlyOneInvoice() throws Exception {
        // Create the landlord via the repository (NOT authService) so no
        // PASSWORD_SET audit row leaks into the shared DB and disturbs the
        // Phase 1 global audit counts.
        User caller = userRepository.save(new User(uniqueEmail("concurrent"), "hash", Role.LANDLORD));
        String token = tokenFor(caller);
        String buildingId = createBuilding(token);
        String roomId = createRoom(token, buildingId);
        String tenantId = createTenant(token, "Nguyen Van A");
        String contractId = createContract(token, roomId, tenantId, "2026-08-01", "2026-08-31");

        GenerateInvoicesRequest request = new GenerateInvoicesRequest(YearMonth.of(2026, 8),
                Long.parseLong(buildingId));
        CurrentUser currentUser = new CurrentUser(caller.getId(), caller.getRole());

        int threads = 4;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<GenerateInvoicesResponse>> futures = new ArrayList<>();
        List<Throwable> unexpected = java.util.Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    return generationService.generate(currentUser, request);
                } catch (InvoiceAlreadyExistsException e) {
                    return null;
                } catch (DataIntegrityViolationException e) {
                    unexpected.add(e);
                    return null;
                }
            }));
        }
        ready.await();
        start.countDown();
        for (Future<GenerateInvoicesResponse> future : futures) {
            future.get();
        }
        executor.shutdown();

        assertThat(unexpected).isEmpty();

        Integer nonCancelled = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice WHERE contract_id = ? AND status <> 'CANCELLED'",
                Integer.class, Long.parseLong(contractId));
        assertThat(nonCancelled).isEqualTo(1);
    }
}