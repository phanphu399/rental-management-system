package com.rental.billing.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.billing.domain.InvoiceAdjustment;

public interface InvoiceAdjustmentRepository extends JpaRepository<InvoiceAdjustment, Long> {
}
