package de.kontower.kontower.account.application;

/**
 * Thrown by the {@link TransactionRunner} when a use case conflicts with another transaction that
 * ran at the same time, e.g. because both changed the same account.
 * <p>
 * The transaction was rolled back and nothing was stored, so the whole use case can safely be run
 * again in a new transaction. It must not be retried inside the failed one.
 */
public class ConcurrencyConflictException extends RuntimeException {

    public ConcurrencyConflictException(Throwable cause) {
        super("the transaction conflicted with a concurrent change and was rolled back", cause);
    }
}
