package com.rental.billing.infrastructure;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.rental.billing.domain.InvoiceLineItem;

public interface InvoiceLineItemRepository extends JpaRepository<InvoiceLineItem, Long> {

    List<InvoiceLineItem> findByInvoiceIdOrderByIdAsc(Long invoiceId);
}
