package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.application.ConcurrencyConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.TransactionDefinition;

/** Exception translation of {@link SpringTransactionRunner}, without a database. */
class SpringTransactionRunnerTest {

    private final StubTransactionManager transactionManager = new StubTransactionManager();
    private final SpringTransactionRunner runner = new SpringTransactionRunner(transactionManager);

    @Test
    void translatesConflictsThrownByTheWorkAfterRollingBack() {
        for (RuntimeException failure : new RuntimeException[] {
                new OptimisticLockingFailureException("stale"), new CannotAcquireLockException("deadlock")}) {
            transactionManager.rollbacks = 0;

            assertThatThrownBy(() -> runner.inTransaction(() -> {
                throw failure;
            })).isInstanceOf(ConcurrencyConflictException.class).hasCause(failure);

            assertThat(transactionManager.rollbacks).isEqualTo(1);
        }
    }

    @Test
    void translatesConflictsThrownByTheCommit() {
        transactionManager.commitFailure = new OptimisticLockingFailureException("stale at commit");

        assertThatThrownBy(() -> runner.inTransaction(() -> "done"))
                .isInstanceOf(ConcurrencyConflictException.class)
                .hasCause(transactionManager.commitFailure);
    }

    @Test
    void translatesConflictsInReadOnlyTransactions() {
        CannotAcquireLockException failure = new CannotAcquireLockException("lock");

        assertThatThrownBy(() -> runner.inReadOnlyTransaction(() -> {
            throw failure;
        })).isInstanceOf(ConcurrencyConflictException.class).hasCause(failure);
    }

    @Test
    void doesNotReportAnUnknownCommitOutcomeAsAConflict() {
        transactionManager.commitFailure = new TransactionSystemException("connection lost during commit");

        assertThatThrownBy(() -> runner.inTransaction(() -> "done")).isSameAs(transactionManager.commitFailure);
    }

    @Test
    void passesOtherExceptionsOnUnchanged() {
        for (RuntimeException failure : new RuntimeException[] {
                new IllegalStateException("domain rule"), new DataIntegrityViolationException("constraint"),
                new ConcurrencyConflictException(new RuntimeException("inner call"))}) {
            assertThatThrownBy(() -> runner.inTransaction(() -> {
                throw failure;
            })).isSameAs(failure);
        }
    }

    private static final class StubTransactionManager extends AbstractPlatformTransactionManager {
        private RuntimeException commitFailure;
        private int rollbacks;

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            if (commitFailure != null) {
                throw commitFailure;
            }
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            rollbacks++;
        }
    }
}
