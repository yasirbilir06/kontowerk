package de.kontower.kontower.account.application;

import java.util.UUID;

/**
 * Thrown when a requested account does not exist.
 */
public class AccountNotFoundException extends RuntimeException {

    private final UUID accountId;

    public AccountNotFoundException(UUID accountId) {
        super("account " + accountId + " was not found");
        this.accountId = accountId;
    }

    public UUID accountId() {
        return accountId;
    }
}
