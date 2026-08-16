package com.rental.payment.infrastructure;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.rental.payment.domain.PaymentAllocation;

public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, Long> {

    /** True when the invoice has at least one allocation of a RECORDED (live) payment. */
    @Query("""
            SELECT CASE WHEN COUNT(a) > 0 THEN TRUE ELSE FALSE END
            FROM PaymentAllocation a
            JOIN Payment p ON p.id = a.paymentId
            WHERE a.invoiceId = :invoiceId AND p.status = 'RECORDED'
            """)
    boolean existsLiveByInvoiceId(@Param("invoiceId") Long invoiceId);

    List<PaymentAllocation> findByPaymentIdOrderByIdAsc(Long paymentId);

    List<PaymentAllocation> findByPaymentIdInOrderByPaymentIdAsc(List<Long> paymentIds);

    List<PaymentAllocation> findAllByInvoiceIdOrderByIdAsc(Long invoiceId);

    @Query("""
            SELECT a FROM PaymentAllocation a
            JOIN Payment p ON p.id = a.paymentId
            WHERE a.invoiceId = :invoiceId AND p.status = 'RECORDED'
            ORDER BY a.id
            """)
    List<PaymentAllocation> findLiveByInvoiceId(@Param("invoiceId") Long invoiceId);
}