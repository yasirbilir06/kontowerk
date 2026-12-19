package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.account.domain.Iban;
import de.kontower.kontower.account.domain.Money;
import de.kontower.kontower.support.postgres.PostgresTestcontainersConfiguration;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Currency;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * Integration tests for {@link JpaAccountRepositoryAdapter} against PostgreSQL in Docker.
 * <p>
 * The adapter is not a Spring bean yet (wiring is a later step), so it is created here from
 * the real Spring Data repository. The database is shared with the other PostgreSQL test
 * classes, so every test uses fresh ids and IBANs.
 */
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
@ActiveProfiles("postgres")
@Import(PostgresTestcontainersConfiguration.class)
class JpaAccountRepositoryAdapterPostgresTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    @Autowired
    private SpringDataAccountRepository springDataRepository;

    @Autowired
    private JdbcClient jdbc;

    private JpaAccountRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JpaAccountRepositoryAdapter(springDataRepository, new AccountJpaMapper());
    }

    @Test
    void savedAccountCanBeReadBack() {
        Account account = newAccount(uniqueIban(), "250.75");

        adapter.save(account);
        Optional<Account> loaded = adapter.findById(account.id());

        assertThat(loaded).isPresent();
        assertSameState(loaded.get(), account);
    }

    @Test
    void findByIdReturnsADomainAccount() {
        Account account = newAccount(uniqueIban(), "0.00");
        adapter.save(account);

        Account loaded = adapter.findById(account.id()).orElseThrow();

        // The port's save returns void; what the application gets back is a domain object
        // rebuilt from the row, not the instance it saved and not a JPA entity.
        assertThat(loaded).isExactlyInstanceOf(Account.class).isNotSameAs(account);
        assertThat(loaded.iban()).isExactlyInstanceOf(Iban.class);
        assertThat(loaded.balance()).isEqualTo(Money.of(BigDecimal.ZERO, EUR));
    }

    @Test
    void findByIdReturnsEmptyForAnUnknownId() {
        assertThat(adapter.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void existsByIbanIsFalseBeforeAndTrueAfterSaving() {
        Iban iban = uniqueIban();
        assertThat(adapter.existsByIban(iban)).isFalse();

        adapter.save(newAccount(iban, "0.00"));

        assertThat(adapter.existsByIban(iban)).isTrue();
    }

    @Test
    void savingAStoredAccountAgainUpdatesItsStateAndVersion() {
        Account account = newAccount(uniqueIban(), "100.00");
        adapter.save(account);
        assertThat(versionOf(account)).isZero();

        account.withdraw(Money.of(new BigDecimal("40.00"), EUR));
        account.freeze();
        adapter.save(account);

        Account loaded = adapter.findById(account.id()).orElseThrow();
        assertThat(loaded.balance()).isEqualTo(Money.of(new BigDecimal("60.00"), EUR));
        assertThat(loaded.status()).isEqualTo(AccountStatus.FROZEN);
        assertThat(versionOf(account)).isEqualTo(1L);
        assertThat(rowCountWithId(account.id())).isEqualTo(1);
    }

    @Test
    void savingUnchangedStateDoesNotIncrementTheVersion() {
        Account account = newAccount(uniqueIban(), "10.00");
        adapter.save(account);

        adapter.save(account);

        assertThat(versionOf(account)).isZero();
    }

    @Test
    void ibanOfAnotherAccountIsRejectedLikeTheInMemoryRepository() {
        Iban iban = uniqueIban();
        Account first = newAccount(iban, "5.00");
        adapter.save(first);
        Account second = newAccount(iban, "0.00");

        assertThatThrownBy(() -> adapter.save(second))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("IBAN is already assigned to another account: " + iban.value());

        assertThat(adapter.findById(second.id())).isEmpty();
        assertSameState(adapter.findById(first.id()).orElseThrow(), first);
    }

    @Test
    void storedAccountWithADifferentIbanIsRejectedLikeTheInMemoryRepository() {
        Account stored = newAccount(uniqueIban(), "0.00");
        adapter.save(stored);
        Account sameIdOtherIban = new Account(stored.id(), stored.customerId(), uniqueIban(),
                stored.balance(), stored.status());

        assertThatThrownBy(() -> adapter.save(sameIdOtherIban))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("account " + stored.id() + " is already stored with a different IBAN");

        assertThat(adapter.findById(stored.id()).orElseThrow().iban()).isEqualTo(stored.iban());
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatThrownBy(() -> adapter.save(null)).isInstanceOf(NullPointerException.class)
                .hasMessage("account must not be null");
        assertThatThrownBy(() -> adapter.existsByIban(null)).isInstanceOf(NullPointerException.class)
                .hasMessage("iban must not be null");
        assertThatThrownBy(() -> adapter.findById(null)).isInstanceOf(NullPointerException.class)
                .hasMessage("id must not be null");
    }

    private Account newAccount(Iban iban, String balance) {
        return new Account(UUID.randomUUID(), UUID.randomUUID(), iban,
                Money.of(new BigDecimal(balance), EUR), AccountStatus.ACTIVE);
    }

    private long versionOf(Account account) {
        return springDataRepository.findById(account.id()).orElseThrow().getVersion();
    }

    private int rowCountWithId(UUID id) {
        return jdbc.sql("SELECT count(*) FROM account WHERE id = ?").param(id).query(Integer.class).single();
    }

    private static void assertSameState(Account actual, Account expected) {
        assertThat(actual.id()).isEqualTo(expected.id());
        assertThat(actual.customerId()).isEqualTo(expected.customerId());
        assertThat(actual.iban()).isEqualTo(expected.iban());
        assertThat(actual.balance()).isEqualTo(expected.balance());
        assertThat(actual.status()).isEqualTo(expected.status());
    }

    /**
     * A random, checksum-valid German test IBAN with the fictional KontoWerk bank code, so tests
     * sharing the database never collide. Check digits: 98 - (BBAN + "DE00" as digits) mod 97.
     */
    private static Iban uniqueIban() {
        String accountNumber = String.format("%010d", ThreadLocalRandom.current().nextLong(1, 10_000_000_000L));
        String bban = "10020030" + accountNumber;
        int check = 98 - new BigInteger(bban + "131400").mod(BigInteger.valueOf(97)).intValue();
        return Iban.of("DE" + String.format("%02d", check) + bban);
    }
}
