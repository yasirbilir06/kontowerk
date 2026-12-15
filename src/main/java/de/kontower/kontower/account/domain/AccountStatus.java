package de.kontower.kontower.account.domain;

/**
 * Lifecycle status of an {@link Account}.
 */
public enum AccountStatus {
    /** Account can receive deposits and allow withdrawals. */
    ACTIVE,
    /** Account is blocked; no deposits or withdrawals are allowed. */
    FROZEN,
    /** Account is terminated; this is a final state. */
    CLOSED
}
