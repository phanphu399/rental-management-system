package com.rental.payment.domain;

/**
 * Payment method (approved V1 set, spec section 11). E-wallet and bank
 * transfers are recorded manually with an optional reference; no gateway calls.
 */
public enum PaymentMethod {
    CASH, BANK_TRANSFER, E_WALLET
}