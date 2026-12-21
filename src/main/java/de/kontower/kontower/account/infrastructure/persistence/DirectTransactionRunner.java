package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.application.TransactionRunner;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * {@link TransactionRunner} for the in-memory profile: runs the work directly.
 * <p>
 * There is no database transaction to open. This gives neither rollback nor isolation:
 * {@code InMemoryAccountRepository} applies every save immediately, and a change made before a
 * later step fails stays in place.
 */
public class DirectTransactionRunner implements TransactionRunner {

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return Objects.requireNonNull(work, "work must not be null").get();
    }

    @Override
    public <T> T inReadOnlyTransaction(Supplier<T> work) {
        return Objects.requireNonNull(work, "work must not be null").get();
    }
}
