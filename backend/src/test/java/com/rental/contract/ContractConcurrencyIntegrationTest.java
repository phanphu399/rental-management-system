package com.rental.contract;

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
import com.rental.contract.api.CreateContractRequest;
import com.rental.contract.api.CreateContractRequest.TenantEntry;
import com.rental.contract.application.ContractService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Phase 3 concurrency: two concurrent contract creations for the same room and
 * overlapping periods. The application pre-check alone cannot serialize them;
 * the DB EXCLUDE constraint (ex_contract_room_no_overlap) guarantees exactly
 * one success. Deliberately NOT @Transactional so each thread commits its own
 * transaction (approved Phase 3 test requirements).
 */
class ContractConcurrencyIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    ContractService contractService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void onlyOneConcurrentOverlappingContractIsCreated() throws Exception {
        User landlord = userRepository.save(new User("concurrent@example.com", "hash", Role.LANDLORD));
        jdbcTemplate.update("INSERT INTO building (owner_id, name, address_line1, ward, district, city) "
                + "VALUES (?, 'Sky Tower', '12 Le Loi', 'Ben Nghe', 'District 1', 'Ho Chi Minh')",
                landlord.getId());
        Long buildingId = jdbcTemplate.queryForObject(
                "SELECT id FROM building WHERE owner_id = ?", Long.class, landlord.getId());
        jdbcTemplate.update("INSERT INTO room (building_id, room_code, floor, room_type, base_price) "
                + "VALUES (?, '101', 1, 'BEDROOM', 2500000)", buildingId);
        Long roomId = jdbcTemplate.queryForObject(
                "SELECT id FROM room WHERE building_id = ?", Long.class, buildingId);
        jdbcTemplate.update("INSERT INTO tenant (full_name, created_by) VALUES ('Nguyen Van A', ?)",
                landlord.getId());
        Long tenantA = jdbcTemplate.queryForObject(
                "SELECT id FROM tenant WHERE created_by = ? ORDER BY id LIMIT 1", Long.class, landlord.getId());
        jdbcTemplate.update("INSERT INTO tenant (full_name, created_by) VALUES ('Tran Thi B', ?)",
                landlord.getId());
        Long tenantB = jdbcTemplate.queryForObject(
                "SELECT id FROM tenant WHERE created_by = ? ORDER BY id DESC LIMIT 1", Long.class, landlord.getId());

        LocalDate start = LocalDate.now();
        LocalDate end = start.plusMonths(1);

        int workers = 2;
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        AtomicInteger created = new AtomicInteger();
        AtomicInteger conflicted = new AtomicInteger();

        CurrentUser caller = new CurrentUser(landlord.getId(), Role.LANDLORD);
        CreateContractRequest requestA = request(roomId, start, end, tenantA);
        CreateContractRequest requestB = request(roomId, start.plusDays(5), end.plusDays(5), tenantB);

        for (CreateContractRequest request : java.util.List.of(requestA, requestB)) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    contractService.create(caller, request);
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
                "SELECT COUNT(*) FROM contract WHERE room_id = ?", Integer.class, roomId);
        assertThat(total).isEqualTo(1);
    }

    private CreateContractRequest request(Long roomId, LocalDate start, LocalDate end, Long tenantId) {
        return new CreateContractRequest(roomId, start, end, "2500000", "2500000", 5,
                java.util.List.of(new TenantEntry(tenantId, true)));
    }
}
