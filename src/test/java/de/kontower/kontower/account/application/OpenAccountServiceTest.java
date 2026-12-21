package de.kontower.kontower.account.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.account.domain.Iban;
import de.kontower.kontower.account.domain.Money;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OpenAccountServiceTest {

    /** Public documentation example IBANs, not real personal accounts. */
    private static final Iban IBAN_A = Iban.of("DE89370400440532013000");
    private static final Iban IBAN_B = Iban.of("DE68210501700012345678");

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    private final RecordingTransactionRunner transactions = new RecordingTransactionRunner();
    private final FakeAccountRepository repository = new FakeAccountRepository(transactions);

    private OpenAccountService serviceGenerating(Iban... ibans) {
        return new OpenAccountService(repository, new StubIbanGenerator(ibans), transactions);
    }

    // --- successful opening ---

    @Test
    void opensAccountForGivenCustomer() {
        Account account = serviceGenerating(IBAN_A).openAccount(CUSTOMER_ID);

        assertThat(account.customerId()).isEqualTo(CUSTOMER_ID);
        assertThat(account.id()).isNotNull();
    }

    @Test
    void newAccountHasZeroEuroBalance() {
        Account account = serviceGenerating(IBAN_A).openAccount(CUSTOMER_ID);

        assertThat(account.balance()).isEqualTo(Money.of(new BigDecimal("0.00"), Currency.getInstance("EUR")));
    }

    @Test
    void newAccountIsActive() {
        Account account = serviceGenerating(IBAN_A).openAccount(CUSTOMER_ID);

        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void newAccountGetsGeneratedIban() {
        Account account = serviceGenerating(IBAN_A).openAccount(CUSTOMER_ID);

        assertThat(account.iban()).isEqualTo(IBAN_A);
    }

    @Test
    void newAccountIsSavedInRepository() {
        Account account = serviceGenerating(IBAN_A).openAccount(CUSTOMER_ID);

        assertThat(repository.saved).containsExactly(account);
    }

    @Test
    void eachOpenedAccountGetsItsOwnId() {
        OpenAccountService service = serviceGenerating(IBAN_A, IBAN_B);

        Account first = service.openAccount(CUSTOMER_ID);
        Account second = service.openAccount(CUSTOMER_ID);

        assertThat(first.id()).isNotEqualTo(second.id());
        assertThat(repository.saved).containsExactly(first, second);
    }

    // --- transaction boundary ---

    @Test
    void runsTheWholeUseCaseInOneReadWriteTransaction() {
        serviceGenerating(IBAN_A).openAccount(CUSTOMER_ID);

        assertThat(transactions.readWriteTransactions).isEqualTo(1);
        assertThat(transactions.readOnlyTransactions).isZero();
        assertThat(repository.callsOutsideTransaction).isZero();
        assertThat(transactions.isActive()).isFalse();
    }

    @Test
    void ibanRetriesRunInsideTheSameTransaction() {
        repository.assignedIbans.add(IBAN_A);

        new OpenAccountService(repository, new StubIbanGenerator(IBAN_A, IBAN_B), transactions)
                .openAccount(CUSTOMER_ID);

        assertThat(transactions.readWriteTransactions).isEqualTo(1);
        assertThat(repository.callsOutsideTransaction).isZero();
    }

    @Test
    void nullCustomerIdIsRejectedBeforeAnyTransactionStarts() {
        assertThatThrownBy(() -> serviceGenerating(IBAN_A).openAccount(null))
                .isInstanceOf(NullPointerException.class);

        assertThat(transactions.readWriteTransactions).isZero();
    }

    // --- duplicate IBANs ---

    @Test
    void retriesWhenGeneratedIbanIsAlreadyAssigned() {
        repository.assignedIbans.add(IBAN_A);
        StubIbanGenerator generator = new StubIbanGenerator(IBAN_A, IBAN_B);
        OpenAccountService service = new OpenAccountService(repository, generator, transactions);

        Account account = service.openAccount(CUSTOMER_ID);

        assertThat(account.iban()).isEqualTo(IBAN_B);
        assertThat(generator.calls).isEqualTo(2);
    }

    @Test
    void failsClearlyAfterMaxAttemptsWhenOnlyAssignedIbansAreGenerated() {
        repository.assignedIbans.add(IBAN_A);
        StubIbanGenerator generator = new StubIbanGenerator(IBAN_A);
        OpenAccountService service = new OpenAccountService(repository, generator, transactions);

        assertThatThrownBy(() -> service.openAccount(CUSTOMER_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unassigned IBAN");
        assertThat(generator.calls).isEqualTo(OpenAccountService.MAX_IBAN_ATTEMPTS);
        assertThat(repository.saved).isEmpty();
    }

    @Test
    void rejectsNullIbanFromGenerator() {
        OpenAccountService service = new OpenAccountService(repository, () -> null, transactions);

        assertThatThrownBy(() -> service.openAccount(CUSTOMER_ID))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("IbanGenerator");
        assertThat(repository.saved).isEmpty();
    }

    // --- input validation ---

    @Test
    void rejectsNullCustomerId() {
        StubIbanGenerator generator = new StubIbanGenerator(IBAN_A);
        OpenAccountService service = new OpenAccountService(repository, generator, transactions);

        assertThatThrownBy(() -> service.openAccount(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("customerId");
        assertThat(generator.calls).isZero();
        assertThat(repository.saved).isEmpty();
    }

    @Test
    void rejectsMissingDependencies() {
        assertThatThrownBy(() -> new OpenAccountService(null, new StubIbanGenerator(IBAN_A), transactions))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("accountRepository");
        assertThatThrownBy(() -> new OpenAccountService(repository, null, transactions))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("ibanGenerator");
        assertThatThrownBy(() -> new OpenAccountService(repository, new StubIbanGenerator(IBAN_A), null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("transactionRunner");
    }

    // --- test doubles ---

    /** Returns the given IBANs in order; keeps returning the last one when exhausted. */
    private static final class StubIbanGenerator implements IbanGenerator {
        private final List<Iban> sequence;
        private int calls;

        StubIbanGenerator(Iban... ibans) {
            this.sequence = List.of(ibans);
        }

        @Override
        public Iban generate() {
            Iban next = sequence.get(Math.min(calls, sequence.size() - 1));
            calls++;
            return next;
        }
    }

    /**
     * Records saved accounts; {@code assignedIbans} simulates IBANs owned by pre-existing accounts.
     * Counts calls made while no transaction is active.
     */
    private static final class FakeAccountRepository implements AccountRepository {
        private final List<Account> saved = new ArrayList<>();
        private final Set<Iban> assignedIbans = new HashSet<>();
        private final RecordingTransactionRunner transactions;
        private int callsOutsideTransaction;

        FakeAccountRepository(RecordingTransactionRunner transactions) {
            this.transactions = transactions;
        }

        private void recordCall() {
            if (!transactions.isActive()) {
                callsOutsideTransaction++;
            }
        }

        @Override
        public void save(Account account) {
            recordCall();
            saved.add(account);
            assignedIbans.add(account.iban());
        }

        @Override
        public boolean existsByIban(Iban iban) {
            recordCall();
            return assignedIbans.contains(iban);
        }

        @Override
        public Optional<Account> findById(UUID id) {
            recordCall();
            return saved.stream().filter(account -> account.id().equals(id)).findFirst();
        }
    }
}
