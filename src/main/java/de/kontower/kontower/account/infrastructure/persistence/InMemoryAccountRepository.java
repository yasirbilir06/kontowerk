package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.Iban;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Temporary in-memory {@link AccountRepository} for development and tests. Not durable.
 * <p>
 * Two maps are kept in sync: accounts by id (one entry per id, so duplicate ids are
 * impossible) and account ids by IBAN (fast uniqueness lookup, like a unique index).
 * All methods are {@code synchronized} so that both maps are always updated together.
 * Accounts are stored by reference, so changes to a saved account object are visible
 * without saving again; a real database adapter will not behave this way.
 */
public class InMemoryAccountRepository implements AccountRepository {

    private final Map<UUID, Account> accountsById = new HashMap<>();
    private final Map<Iban, UUID> accountIdsByIban = new HashMap<>();

    @Override
    public synchronized void save(Account account) {
        Objects.requireNonNull(account, "account must not be null");

        UUID ibanOwner = accountIdsByIban.get(account.iban());
        if (ibanOwner != null && !ibanOwner.equals(account.id())) {
            throw new IllegalStateException("IBAN is already assigned to another account: " + account.iban().value());
        }
        Account stored = accountsById.get(account.id());
        if (stored != null && !stored.iban().equals(account.iban())) {
            throw new IllegalStateException("account " + account.id() + " is already stored with a different IBAN");
        }

        accountsById.put(account.id(), account);
        accountIdsByIban.put(account.iban(), account.id());
    }

    @Override
    public synchronized boolean existsByIban(Iban iban) {
        Objects.requireNonNull(iban, "iban must not be null");
        return accountIdsByIban.containsKey(iban);
    }

    @Override
    public synchronized Optional<Account> findById(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return Optional.ofNullable(accountsById.get(id));
    }

    /** Not part of the port; used to inspect stored state in tests. */
    synchronized int count() {
        return accountsById.size();
    }
}
