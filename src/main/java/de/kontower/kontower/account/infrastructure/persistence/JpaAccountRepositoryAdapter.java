package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.Iban;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * PostgreSQL implementation of the {@link AccountRepository} port, built on
 * {@link SpringDataAccountRepository} and {@link AccountJpaMapper}.
 * <p>
 * Behaves like {@link InMemoryAccountRepository}:
 * <ul>
 *   <li>{@code save} is an upsert: a new id inserts a row, a stored id replaces its balance and
 *       status. Hibernate manages {@code version} (optimistic locking).</li>
 *   <li>An IBAN that belongs to a different account throws {@link IllegalStateException}, as the
 *       port requires. The database's unique constraint {@value #IBAN_UNIQUE_CONSTRAINT} is the
 *       guard, so this also holds under concurrency.</li>
 *   <li>Saving a stored id with a different IBAN throws {@link IllegalStateException}.</li>
 * </ul>
 * Transactions: this adapter opens none itself. Each Spring Data call runs in its own
 * repository transaction unless the caller already has one. {@code saveAndFlush} makes
 * constraint violations surface inside {@link #save}, also when a surrounding transaction is
 * added later, so they can be translated here.
 */
public class JpaAccountRepositoryAdapter implements AccountRepository {

    /** Name of the unique constraint on {@code account.iban} in {@code V1__create_account_table.sql}. */
    static final String IBAN_UNIQUE_CONSTRAINT = "uk_account_iban";

    private final SpringDataAccountRepository repository;
    private final AccountJpaMapper mapper;

    public JpaAccountRepositoryAdapter(SpringDataAccountRepository repository, AccountJpaMapper mapper) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
    }

    @Override
    public void save(Account account) {
        Objects.requireNonNull(account, "account must not be null");

        AccountJpaEntity row = repository.findById(account.id())
                .map(stored -> updatedRow(stored, account))
                .orElseGet(() -> mapper.toEntity(account));

        try {
            repository.saveAndFlush(row);
        } catch (DataIntegrityViolationException e) {
            if (violates(e, IBAN_UNIQUE_CONSTRAINT)) {
                throw new IllegalStateException(
                        "IBAN is already assigned to another account: " + account.iban().value(), e);
            }
            throw e;
        }
    }

    @Override
    public boolean existsByIban(Iban iban) {
        Objects.requireNonNull(iban, "iban must not be null");
        return repository.existsByIban(iban.value());
    }

    @Override
    public Optional<Account> findById(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return repository.findById(id).map(mapper::toDomain);
    }

    /** Copies the mutable state onto the stored row, which keeps its id, IBAN and version. */
    private AccountJpaEntity updatedRow(AccountJpaEntity stored, Account account) {
        if (!stored.getIban().equals(account.iban().value())) {
            throw new IllegalStateException("account " + account.id() + " is already stored with a different IBAN");
        }
        AccountJpaEntity desired = mapper.toEntity(account);
        stored.updateState(desired.getBalanceAmount(), desired.getBalanceCurrency(), desired.getStatus());
        return stored;
    }

    private static boolean violates(DataIntegrityViolationException e, String constraintName) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return constraintName.equalsIgnoreCase(violation.getConstraintName());
            }
        }
        return false;
    }
}
