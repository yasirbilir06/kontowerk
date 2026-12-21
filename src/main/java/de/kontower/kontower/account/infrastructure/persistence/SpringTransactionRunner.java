package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.application.ConcurrencyConflictException;
import de.kontower.kontower.account.application.TransactionRunner;
import java.util.Objects;
import java.util.function.Supplier;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * {@link TransactionRunner} backed by Spring's {@link PlatformTransactionManager} (JPA in the
 * {@code postgres} profile), using {@link TransactionTemplate} with the default propagation
 * {@code REQUIRED}: a new transaction is started, or an existing one is joined.
 * <p>
 * Spring Data repository calls, Hibernate and {@code JdbcClient} inside the work all use this
 * transaction. Any exception from the work rolls it back.
 * <p>
 * Spring's {@link ConcurrencyFailureException} (optimistic locking, deadlock, lock timeout) becomes
 * {@link ConcurrencyConflictException}. It is caught around {@code execute}, not inside the work,
 * because a conflict may only surface when the commit flushes. Everything else is rethrown
 * unchanged. That includes {@code TransactionSystemException}: after a failed commit it can be
 * unknown whether the data was stored, so it must not be reported as a safely retryable conflict.
 */
class SpringTransactionRunner implements TransactionRunner {

    private final TransactionTemplate readWrite;
    private final TransactionTemplate readOnly;

    SpringTransactionRunner(PlatformTransactionManager transactionManager) {
        Objects.requireNonNull(transactionManager, "transactionManager must not be null");
        this.readWrite = new TransactionTemplate(transactionManager);
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        Objects.requireNonNull(work, "work must not be null");
        return execute(readWrite, work);
    }

    @Override
    public <T> T inReadOnlyTransaction(Supplier<T> work) {
        Objects.requireNonNull(work, "work must not be null");
        return execute(readOnly, work);
    }

    private static <T> T execute(TransactionTemplate template, Supplier<T> work) {
        try {
            return template.execute(status -> work.get());
        } catch (ConcurrencyFailureException e) {
            throw new ConcurrencyConflictException(e);
        }
    }
}
