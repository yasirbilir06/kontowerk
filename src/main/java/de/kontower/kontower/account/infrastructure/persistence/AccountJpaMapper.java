package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.Iban;
import de.kontower.kontower.account.domain.Money;
import java.util.Currency;
import java.util.Objects;

/**
 * Converts between the domain {@link Account} and its persistence model {@link AccountJpaEntity}.
 * <p>
 * Stateless and framework-free; the persistence adapter creates it with {@code new}.
 * Package-private, because only this persistence package needs it.
 * <p>
 * Rules:
 * <ul>
 *   <li>{@code Money} is split into {@code balanceAmount} and the ISO 4217 code
 *       {@code balanceCurrency}, and rebuilt with {@link Money#of} and
 *       {@link Currency#getInstance(String)}.</li>
 *   <li>{@code Iban} is stored as its normalized string value and rebuilt with {@link Iban#of}.</li>
 *   <li>The domain is rebuilt through its public factories and constructor, so every domain
 *       validation (IBAN checksum, non-negative amount, scale 2, CLOSED implies a zero balance)
 *       runs again on data read from the database. Invalid data is never silently accepted.</li>
 *   <li>{@code version} is a persistence concern and is not part of the domain:
 *       {@link #toEntity} returns a new row with {@code version == null}. Updating an existing
 *       row, which keeps its version, is the adapter's job.</li>
 * </ul>
 * Null input throws {@link NullPointerException}, consistent with the domain.
 */
final class AccountJpaMapper {

    /**
     * Maps a domain account to a new, not yet persisted entity.
     *
     * @throws NullPointerException if {@code account} is null
     */
    AccountJpaEntity toEntity(Account account) {
        Objects.requireNonNull(account, "account must not be null");
        Money balance = account.balance();
        return new AccountJpaEntity(
                account.id(),
                account.customerId(),
                account.iban().value(),
                balance.amount(),
                balance.currency().getCurrencyCode(),
                account.status());
    }

    /**
     * Rebuilds a domain account from a stored entity, running the domain validations.
     *
     * @throws NullPointerException     if {@code entity} or one of its values is null
     * @throws IllegalArgumentException if a stored value is invalid (IBAN, currency code, negative
     *                                  amount) or breaks an account invariant (CLOSED with a balance)
     */
    Account toDomain(AccountJpaEntity entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        String currencyCode = Objects.requireNonNull(entity.getBalanceCurrency(), "balanceCurrency must not be null");
        return new Account(
                entity.getId(),
                entity.getCustomerId(),
                Iban.of(entity.getIban()),
                Money.of(entity.getBalanceAmount(), Currency.getInstance(currencyCode)),
                entity.getStatus());
    }
}
