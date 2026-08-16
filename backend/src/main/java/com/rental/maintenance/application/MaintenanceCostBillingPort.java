package com.rental.maintenance.application;

/**
 * Cross-feature seam for maintenance cost billing (approved Phase 7 decision
 * 14, same pattern as InvoiceCancelGuard). The maintenance module defines the
 * contract; billing.application implements it. Called inside the COMPLETE
 * transaction so the OTHER line (add or reconcile) commits atomically with the
 * status change. The billing implementation is idempotent: the partial unique
 * index on invoice_line_item.source_maintenance_request_id (V18) guarantees
 * exactly-once, and no DRAFT target invoice means the composer bills on the
 * next generation.
 */
public interface MaintenanceCostBillingPort {

    void billOnCompletion(long maintenanceRequestId);
}