package de.kontower.kontower.account.api.response;

import de.kontower.kontower.account.domain.Account;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * HTTP representation of an account. Decouples the JSON contract from the domain model.
 */
public record AccountResponse(
        UUID accountId,
        UUID customerId,
        String iban,
        BigDecimal balance,
        String currency,
        String status) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.id(),
                account.customerId(),
                account.iban().value(),
                account.balance().amount(),
                account.balance().currency().getCurrencyCode(),
                account.status().name());
    }
}
