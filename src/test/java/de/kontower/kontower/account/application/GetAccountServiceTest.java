package de.kontower.kontower.account.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.account.domain.Iban;
import de.kontower.kontower.account.domain.Money;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GetAccountServiceTest {

    /** Public documentation example IBAN, not a real personal account. */
    private static final Iban IBAN = Iban.of("DE89370400440532013000");

    private final FakeAccountRepository repository = new FakeAccountRepository();
    private final RecordingTransactionRunner transactions = new RecordingTransactionRunner();
    private final GetAccountService service = new GetAccountService(repository, transactions);

    private static Account account() {
        return new Account(UUID.randomUUID(), UUID.randomUUID(), IBAN,
                Money.of(new BigDecimal("12.34"), Currency.getInstance("EUR")), AccountStatus.ACTIVE);
    }

    @Test
    void returnsExistingAccount() {
        Account account = account();
        repository.save(account);

        assertThat(service.getAccount(account.id())).isSameAs(account);
    }

    @Test
    void throwsAccountNotFoundForUnknownId() {
        UUID unknownId = UUID.randomUUID();

        assertThatThrownBy(() -> service.getAccount(unknownId))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining(unknownId.toString())
                .satisfies(e -> assertThat(((AccountNotFoundException) e).accountId()).isEqualTo(unknownId));
    }

    @Test
    void readsInOneReadOnlyTransaction() {
        Account account = account();
        repository.save(account);

        service.getAccount(account.id());
        assertThatThrownBy(() -> service.getAccount(UUID.randomUUID()))
                .isInstanceOf(AccountNotFoundException.class);

        assertThat(transactions.readOnlyTransactions).isEqualTo(2);
        assertThat(transactions.readWriteTransactions).isZero();
    }

    @Test
    void rejectsNullAccountId() {
        assertThatThrownBy(() -> service.getAccount(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("accountId");
    }

    @Test
    void rejectsMissingRepository() {
        assertThatThrownBy(() -> new GetAccountService(repository, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("transactionRunner");
        assertThatThrownBy(() -> new GetAccountService(null, transactions))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("accountRepository");
    }

    private static final class FakeAccountRepository implements AccountRepository {
        private final Map<UUID, Account> accounts = new HashMap<>();

        @Override
        public void save(Account account) {
            accounts.put(account.id(), account);
        }

        @Override
        public boolean existsByIban(Iban iban) {
            return accounts.values().stream().anyMatch(account -> account.iban().equals(iban));
        }

        @Override
        public Optional<Account> findById(UUID id) {
            return Optional.ofNullable(accounts.get(id));
        }
    }
}
