package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.application.ConcurrencyConflictException;
import de.kontower.kontower.account.application.TransactionRunner;
import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.account.domain.Iban;
import de.kontower.kontower.account.domain.Money;
import de.kontower.kontower.support.postgres.PostgresIntegrationTest;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Currency;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * {@link SpringTransactionRunner} with the real JPA adapter on PostgreSQL in Docker: commit,
 * rollback, read-only mode, joining, and the reason the port exists, which is detecting
 * concurrent changes across a whole read-modify-write use case.
 */
@PostgresIntegrationTest
class SpringTransactionRunnerPostgresTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    @Autowired
    private TransactionRunner transactionRunner;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private SpringDataAccountRepository springDataRepository;

    @Test
    void postgresProfileUsesSpringManagedTransactions() {
        assertThat(transactionRunner).isInstanceOf(SpringTransactionRunner.class);
    }

    @Test
    void commitsWhenTheWorkReturns() {
        Account account = newAccount("10.00");

        transactionRunner.inTransaction(() -> {
            accountRepository.save(account);
            return null;
        });

        assertThat(accountRepository.findById(account.id())).isPresent();
    }

    @Test
    void rollsBackAndRethrowsWhenTheWorkThrows() {
        Account account = newAccount("10.00");
        RuntimeException failure = new RuntimeException("step after save failed");

        assertThatThrownBy(() -> transactionRunner.inTransaction(() -> {
            accountRepository.save(account);
            throw failure;
        })).isSameAs(failure);

        assertThat(accountRepository.findById(account.id())).isEmpty();
    }

    @Test
    void innerCallsJoinTheOuterTransaction() {
        Account account = newAccount("10.00");

        assertThatThrownBy(() -> transactionRunner.inTransaction(() -> {
            transactionRunner.inTransaction(() -> {
                accountRepository.save(account);
                return null;
            });
            throw new IllegalStateException("outer step failed");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(accountRepository.findById(account.id())).isEmpty();
    }

    @Test
    void runsReadOnlyAndReadWriteTransactions() {
        boolean readOnly = transactionRunner.inReadOnlyTransaction(
                () -> TransactionSynchronizationManager.isActualTransactionActive()
                        && TransactionSynchronizationManager.isCurrentTransactionReadOnly());
        boolean readWrite = transactionRunner.inTransaction(
                () -> TransactionSynchronizationManager.isActualTransactionActive()
                        && !TransactionSynchronizationManager.isCurrentTransactionReadOnly());

        assertThat(readOnly).isTrue();
        assertThat(readWrite).isTrue();
    }

    /**
     * Two deposits read the same balance (100.00) before either saves. A saves after B committed.
     * In one transaction, A's account keeps the version it was read with, so A's save is
     * rejected instead of overwriting B's deposit.
     */
    @Test
    void detectsAConcurrentChangeAcrossTheWholeUseCase() throws Exception {
        Account stored = newAccount("100.00");
        accountRepository.save(stored);

        CompletableFuture<Void> depositA = interleavedDeposits(stored.id(), work -> transactionRunner.inTransaction(work));

        assertThatThrownBy(depositA::join)
                .cause()
                .isInstanceOf(ConcurrencyConflictException.class)
                .hasCauseInstanceOf(OptimisticLockingFailureException.class);
        assertThat(balanceOf(stored.id())).isEqualByComparingTo("130.00");
    }

    /**
     * Changes the managed row without flushing, so the work itself succeeds and the conflict only
     * surfaces when the commit flushes.
     */
    @Test
    void translatesAConflictThatOnlySurfacesAtCommit() {
        Account stored = newAccount("100.00");
        accountRepository.save(stored);
        AtomicBoolean workCompleted = new AtomicBoolean();

        assertThatThrownBy(() -> transactionRunner.inTransaction(() -> {
            AccountJpaEntity row = springDataRepository.findById(stored.id()).orElseThrow();
            CompletableFuture.runAsync(() -> deposit(stored.id(), "30.00")).join();
            row.updateState(new BigDecimal("150.00"), "EUR", AccountStatus.ACTIVE);
            workCompleted.set(true);
            return null;
        })).isInstanceOf(ConcurrencyConflictException.class)
                .hasCauseInstanceOf(OptimisticLockingFailureException.class);

        assertThat(workCompleted).isTrue();
        assertThat(balanceOf(stored.id())).isEqualByComparingTo("130.00");
    }

    @Test
    void aConflictedUseCaseSucceedsWhenRunAgain() throws Exception {
        Account stored = newAccount("100.00");
        accountRepository.save(stored);
        CompletableFuture<Void> depositA = interleavedDeposits(stored.id(), work -> transactionRunner.inTransaction(work));
        assertThat(depositA).isCompletedExceptionally();

        deposit(stored.id(), "50.00");

        assertThat(balanceOf(stored.id())).isEqualByComparingTo("180.00");
    }

    /**
     * The same interleaving without a use-case transaction: the adapter reloads the current
     * version at save time, so A silently overwrites B. This is the lost update the
     * {@link TransactionRunner} prevents.
     */
    @Test
    void withoutAUseCaseTransactionTheSameInterleavingLosesAnUpdate() throws Exception {
        Account stored = newAccount("100.00");
        accountRepository.save(stored);

        CompletableFuture<Void> depositA = interleavedDeposits(stored.id(), Supplier::get);

        depositA.join();
        assertThat(balanceOf(stored.id())).isEqualByComparingTo("150.00"); // should be 180.00
    }

    /**
     * A reads the account, waits until B has deposited 30.00 and committed, then deposits 50.00
     * and saves. Returns A's outcome.
     */
    private CompletableFuture<Void> interleavedDeposits(UUID id, Boundary boundary) throws Exception {
        CountDownLatch aHasRead = new CountDownLatch(1);
        CountDownLatch bHasCommitted = new CountDownLatch(1);

        CompletableFuture<Void> depositA = CompletableFuture.runAsync(() -> boundary.run(() -> {
            Account account = accountRepository.findById(id).orElseThrow();
            aHasRead.countDown();
            await(bHasCommitted);
            account.deposit(Money.of(new BigDecimal("50.00"), EUR));
            accountRepository.save(account);
            return null;
        }));

        await(aHasRead);
        boundary.run(() -> {
            Account account = accountRepository.findById(id).orElseThrow();
            account.deposit(Money.of(new BigDecimal("30.00"), EUR));
            accountRepository.save(account);
            return null;
        });
        bHasCommitted.countDown();

        try {
            depositA.get(30, TimeUnit.SECONDS);
        } catch (Exception ignored) {
            // the caller inspects the outcome through the future
        }
        return depositA;
    }

    @FunctionalInterface
    private interface Boundary {
        void run(Supplier<Void> work);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("timed out waiting for the other deposit");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private void deposit(UUID id, String amount) {
        transactionRunner.inTransaction(() -> {
            Account account = accountRepository.findById(id).orElseThrow();
            account.deposit(Money.of(new BigDecimal(amount), EUR));
            accountRepository.save(account);
            return null;
        });
    }

    private BigDecimal balanceOf(UUID id) {
        return accountRepository.findById(id).orElseThrow().balance().amount();
    }

    private static Account newAccount(String balance) {
        return new Account(UUID.randomUUID(), UUID.randomUUID(), uniqueIban(),
                Money.of(new BigDecimal(balance), EUR), AccountStatus.ACTIVE);
    }

    /** Random checksum-valid IBAN on branch 998, which the KontoWerk generator never produces. */
    private static Iban uniqueIban() {
        String accountNumber = "998" + String.format(Locale.ROOT, "%07d", ThreadLocalRandom.current().nextLong(10_000_000L));
        String bban = "10020030" + accountNumber;
        int check = 98 - new BigInteger(bban + "131400").mod(BigInteger.valueOf(97)).intValue();
        return Iban.of("DE" + String.format(Locale.ROOT, "%02d", check) + bban);
    }
}
