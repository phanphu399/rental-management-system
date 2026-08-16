package com.rental.payment.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.payment.domain.Payment;
import com.rental.payment.domain.PaymentStatus;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdAndStatus(Long id, PaymentStatus status);

    Optional<Payment> findByIdempotencyKey(UUID idempotencyKey);

    Page<Payment> findByContractIdOrderByCreatedAtDesc(Long contractId, Pageable pageable);

    Page<Payment> findByContractIdInOrderByCreatedAtDesc(List<Long> contractIds, Pageable pageable);

    List<Payment> findByIdIn(List<Long> ids);
}