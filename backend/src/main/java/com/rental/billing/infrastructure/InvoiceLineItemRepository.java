package com.rental.billing.infrastructure;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.billing.domain.InvoiceLineItem;

public interface InvoiceLineItemRepository extends JpaRepository<InvoiceLineItem, Long> {

    List<InvoiceLineItem> findByInvoiceIdOrderByIdAsc(Long invoiceId);

    /**
     * Exactly-once guard for Phase 7 maintenance-cost lines: true when any line
     * already references the request, so the composer and the completion-time
     * reconcile never add a duplicate (V18 partial unique index is the
     * concurrency backstop).
     */
    boolean existsBySourceMaintenanceRequestId(Long sourceMaintenanceRequestId);
}
