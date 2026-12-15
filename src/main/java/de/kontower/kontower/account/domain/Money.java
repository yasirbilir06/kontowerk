package de.kontower.kontower.account.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/**
 * Immutable value object for a non-negative amount of money in a given currency.
 * <p>
 * The amount is always normalized to {@value #SCALE} decimal places using
 * {@link RoundingMode#HALF_EVEN} (banker's rounding). Because every instance has
 * the same scale, the record's generated {@code equals}/{@code hashCode} treat
 * {@code 10}, {@code 10.0} and {@code 10.00} as the same value.
 */
public record Money(BigDecimal amount, Currency currency) {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_EVEN;

    public Money {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must not be negative: " + amount.toPlainString());
        }
        amount = amount.setScale(SCALE, ROUNDING_MODE);
    }

    public static Money of(BigDecimal amount, Currency currency) {
        return new Money(amount, currency);
    }

    /**
     * Returns a new {@code Money} holding the sum of this and {@code other}.
     *
     * @throws NullPointerException     if {@code other} is null
     * @throws IllegalArgumentException if the currencies differ
     */
    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    /**
     * Returns a new {@code Money} holding this minus {@code other}.
     *
     * @throws NullPointerException     if {@code other} is null
     * @throws IllegalArgumentException if the currencies differ or the result would be negative
     */
    public Money subtract(Money other) {
        requireSameCurrency(other);
        BigDecimal result = amount.subtract(other.amount);
        if (result.signum() < 0) {
            throw new IllegalArgumentException(
                    "subtraction would result in a negative amount: "
                            + amount.toPlainString() + " - " + other.amount.toPlainString());
        }
        return new Money(result, currency);
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other must not be null");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "currency mismatch: " + currency.getCurrencyCode() + " vs " + other.currency.getCurrencyCode());
        }
    }
}
