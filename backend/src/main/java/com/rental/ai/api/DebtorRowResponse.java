package com.rental.ai.api;

/**
 * One authoritative contract-debt row enriched for AI display. Debt figures are
 * copied from the authoritative DebtService output (never recalculated by AI);
 * roomId/roomCode enrichment is done only through existing read services.
 * {@code roomCode} is null for tenants (no existing read path exposes room codes
 * to tenants).
 */
public record DebtorRowResponse(Long contractId, Long roomId, String roomCode, String totalOutstanding,
        String overdueAmount, int invoiceCount) {
}