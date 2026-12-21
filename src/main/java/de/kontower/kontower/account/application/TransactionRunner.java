package de.kontower.kontower.account.application;

import java.util.function.Supplier;

/**
 * Port for the transaction boundary of a use case. Implemented in the infrastructure layer, so
 * application services stay free of Spring.
 * <p>
 * Everything a use case does with its ports inside {@code work} runs as one unit: with a
 * database, all reads and writes share one transaction, which commits when {@code work} returns
 * and rolls back when it throws. Inside that transaction an account read at the start of the use
 * case keeps the version it was read with, so a concurrent change committed in between is
 * detected by optimistic locking when the use case saves.
 * <p>
 * Calls may be nested; an inner call joins the outer transaction.
 * <p>
 * A conflict with a concurrent transaction, found while {@code work} runs or at commit, is
 * reported as {@link ConcurrencyConflictException}. All other exceptions are passed on unchanged.
 */
public interface TransactionRunner {

    /**
     * Runs {@code work} in a read-write transaction and returns its result.
     *
     * @throws ConcurrencyConflictException if a concurrent transaction conflicted with this one;
     *                                      nothing was stored
     */
    <T> T inTransaction(Supplier<T> work);

    /**
     * Runs {@code work} in a read-only transaction and returns its result.
     *
     * @throws ConcurrencyConflictException if a concurrent transaction conflicted with this one
     */
    <T> T inReadOnlyTransaction(Supplier<T> work);
}
