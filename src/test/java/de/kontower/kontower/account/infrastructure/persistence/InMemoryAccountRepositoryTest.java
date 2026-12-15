package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.account.domain.Iban;
import de.kontower.kontower.account.domain.Money;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryAccountRepositoryTest {

    /** Public documentation example IBANs, not real personal accounts. */
    private static final Iban IBAN_A = Iban.of("DE89370400440532013000");
    private static final Iban IBAN_B = Iban.of("DE68210501700012345678");

    private final InMemoryAccountRepository repository = new InMemoryAccountRepository();

    private static Account account(UUID id, Iban iban, String balance) {
        return new Account(id, UUID.randomUUID(), iban,
                Money.of(new BigDecimal(balance), Currency.getInstance("EUR")), AccountStatus.ACTIVE);
    }

    @Test
    void savesAccount() {
        Account account = account(UUID.randomUUID(), IBAN_A, "0.00");

        repository.save(account);

        assertThat(repository.findById(account.id())).containsSame(account);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void reportsIbanOfSavedAccountAsExisting() {
        repository.save(account(UUID.randomUUID(), IBAN_A, "0.00"));

        assertThat(repository.existsByIban(IBAN_A)).isTrue();
    }

    @Test
    void reportsUnknownIbanAsNotExisting() {
        repository.save(account(UUID.randomUUID(), IBAN_A, "0.00"));

        assertThat(repository.existsByIban(IBAN_B)).isFalse();
    }

    @Test
    void emptyRepositoryContainsNoIban() {
        assertThat(repository.existsByIban(IBAN_A)).isFalse();
        assertThat(repository.count()).isZero();
    }

    @Test
    void savingSameAccountTwiceKeepsSingleEntry() {
        Account account = account(UUID.randomUUID(), IBAN_A, "0.00");

        repository.save(account);
        repository.save(account);

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void savingAccountWithExistingIdReplacesStoredState() {
        UUID id = UUID.randomUUID();
        Account original = account(id, IBAN_A, "0.00");
        Account updated = account(id, IBAN_A, "50.00");

        repository.save(original);
        repository.save(updated);

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findById(id)).containsSame(updated);
    }

    @Test
    void rejectsDifferentAccountWithAlreadyAssignedIban() {
        repository.save(account(UUID.randomUUID(), IBAN_A, "0.00"));
        Account other = account(UUID.randomUUID(), IBAN_A, "0.00");

        assertThatThrownBy(() -> repository.save(other))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already assigned");
        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findById(other.id())).isEmpty();
    }

    @Test
    void rejectsExistingIdWithDifferentIban() {
        UUID id = UUID.randomUUID();
        repository.save(account(id, IBAN_A, "0.00"));

        assertThatThrownBy(() -> repository.save(account(id, IBAN_B, "0.00")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("different IBAN");
        assertThat(repository.existsByIban(IBAN_B)).isFalse();
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void findsSavedAccountById() {
        Account account = account(UUID.randomUUID(), IBAN_A, "0.00");
        repository.save(account);

        assertThat(repository.findById(account.id())).containsSame(account);
    }

    @Test
    void returnsEmptyForUnknownId() {
        repository.save(account(UUID.randomUUID(), IBAN_A, "0.00"));

        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> repository.save(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> repository.existsByIban(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> repository.findById(null)).isInstanceOf(NullPointerException.class);
    }
}
