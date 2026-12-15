package de.kontower.kontower.account.application;

import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.Iban;
import java.util.Optional;
import java.util.UUID;

/**
 * Port for storing accounts. Implemented by an adapter in the infrastructure layer.
 */
public interface AccountRepository {

    /**
     * Stores the account. Saving an account whose id is already stored replaces the
     * stored state of that same account.
     *
     * @throws IllegalStateException if the IBAN is already assigned to a different account
     */
    void save(Account account);

    /** Returns {@code true} if any stored account has the given IBAN. */
    boolean existsByIban(Iban iban);

    /** Returns the account with the given id, or an empty {@code Optional} if none is stored. */
    Optional<Account> findById(UUID id);
}
