package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.application.OpenAccountService;
import de.kontower.kontower.account.application.TransactionRunner;
import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.infrastructure.iban.AccountNumberSequence;
import de.kontower.kontower.account.infrastructure.iban.BankNumberingPolicy;
import de.kontower.kontower.account.infrastructure.iban.KontoWerkIbanGenerator;
import de.kontower.kontower.support.postgres.PostgresIntegrationTest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * {@link JdbcAccountNumberSequence} against PostgreSQL in Docker. The sequence is shared with
 * the other PostgreSQL tests, so only relative properties (increasing, unique, continuing) are
 * asserted, never specific values.
 */
@PostgresIntegrationTest
class JdbcAccountNumberSequencePostgresTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRunner transactionRunner;

    @Test
    void postgresProfileUsesTheDatabaseSequence() {
        assertThat(context.getBeansOfType(AccountNumberSequence.class).values())
                .singleElement()
                .isInstanceOf(JdbcAccountNumberSequence.class);
    }

    @Test
    void returnsIncreasingValuesFromTheMigratedSequence() {
        JdbcAccountNumberSequence sequence = new JdbcAccountNumberSequence(jdbc);

        long first = sequence.nextValue();
        long second = sequence.nextValue();

        assertThat(first).isPositive();
        assertThat(second).isGreaterThan(first);
        assertThat(currentValueOf(JdbcAccountNumberSequence.ACCOUNT_NUMBER_SEQUENCE)).isEqualTo(second);
    }

    @Test
    void aNewInstanceContinuesWhereThePreviousOneStoppedLikeAfterARestart() {
        long beforeRestart = new JdbcAccountNumberSequence(jdbc).nextValue();

        long afterRestart = new JdbcAccountNumberSequence(jdbc).nextValue();

        assertThat(afterRestart).isGreaterThan(beforeRestart);
    }

    @Test
    void concurrentCallersNeverGetTheSameValue() throws Exception {
        JdbcAccountNumberSequence sequence = new JdbcAccountNumberSequence(jdbc);
        int threads = 8;
        int callsPerThread = 50;
        Callable<List<Long>> caller = () -> {
            List<Long> values = new ArrayList<>(callsPerThread);
            for (int i = 0; i < callsPerThread; i++) {
                values.add(sequence.nextValue());
            }
            return values;
        };

        Set<Long> distinct = new HashSet<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<List<Long>>> results = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                results.add(pool.submit(caller));
            }
            for (Future<List<Long>> result : results) {
                distinct.addAll(result.get());
            }
        }

        assertThat(distinct).hasSize(threads * callsPerThread);
    }

    @Test
    void exhaustedSequenceThrowsIllegalStateException() {
        String name = "test_exhausted_seq_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.sql("CREATE SEQUENCE " + name + " AS BIGINT START WITH 1 MINVALUE 1 MAXVALUE 2 NO CYCLE").update();
        try {
            JdbcAccountNumberSequence sequence = new JdbcAccountNumberSequence(jdbc, name);
            assertThat(sequence.nextValue()).isEqualTo(1L);
            assertThat(sequence.nextValue()).isEqualTo(2L);

            assertThatThrownBy(sequence::nextValue)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("account number sequence " + name + " is exhausted");
        } finally {
            jdbc.sql("DROP SEQUENCE " + name).update();
        }
    }

    @Test
    void rejectsSequenceNamesThatAreNotPlainIdentifiers() {
        assertThatThrownBy(() -> new JdbcAccountNumberSequence(jdbc, "seq'); DROP TABLE account; --"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JdbcAccountNumberSequence(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void openingAccountsKeepsWorkingAfterARestart() {
        // Before: accounts opened with the database sequence.
        OpenAccountService beforeRestart = openAccountServiceWithFreshSequence();
        Set<String> ibans = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            ibans.add(beforeRestart.openAccount(UUID.randomUUID()).iban().value());
        }

        // "Restart": new sequence and generator instances. The in-memory sequence would start at
        // serial 1 again here; the database sequence continues.
        Account afterRestart = openAccountServiceWithFreshSequence().openAccount(UUID.randomUUID());

        assertThat(ibans).hasSize(4);
        assertThat(ibans).doesNotContain(afterRestart.iban().value());
        assertThat(accountRepository.findById(afterRestart.id())).isPresent();
    }

    private OpenAccountService openAccountServiceWithFreshSequence() {
        KontoWerkIbanGenerator generator = new KontoWerkIbanGenerator(
                new JdbcAccountNumberSequence(jdbc), new BankNumberingPolicy("10020030", "001"));
        return new OpenAccountService(accountRepository, generator, transactionRunner);
    }

    private long currentValueOf(String sequence) {
        return jdbc.sql("SELECT last_value FROM " + sequence).query(Long.class).single();
    }
}
