package de.kontower.kontower.account.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class MoneyTest {

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Currency USD = Currency.getInstance("USD");

    @Test
    void createsMoneyInEuro() {
        Money money = Money.of(new BigDecimal("100.00"), EUR);

        assertThat(money.amount()).isEqualTo(new BigDecimal("100.00"));
        assertThat(money.currency()).isEqualTo(EUR);
    }

    @Test
    void keepsAmountWithTwoDecimalPlacesUnchanged() {
        Money money = Money.of(new BigDecimal("12.34"), EUR);

        assertThat(money.amount()).isEqualTo(new BigDecimal("12.34"));
        assertThat(money.amount().scale()).isEqualTo(2);
    }

    @Test
    void padsAmountWithFewerDecimalPlacesToTwo() {
        Money money = Money.of(new BigDecimal("5"), EUR);

        assertThat(money.amount()).isEqualTo(new BigDecimal("5.00"));
    }

    @Test
    void roundsHalfToEvenNeighbourWhenTooManyDecimalPlaces() {
        assertThat(Money.of(new BigDecimal("1.005"), EUR).amount()).isEqualTo(new BigDecimal("1.00"));
        assertThat(Money.of(new BigDecimal("1.015"), EUR).amount()).isEqualTo(new BigDecimal("1.02"));
        assertThat(Money.of(new BigDecimal("1.025"), EUR).amount()).isEqualTo(new BigDecimal("1.02"));
    }

    @Test
    void roundsNonHalfValuesToNearestCent() {
        assertThat(Money.of(new BigDecimal("1.004"), EUR).amount()).isEqualTo(new BigDecimal("1.00"));
        assertThat(Money.of(new BigDecimal("1.006"), EUR).amount()).isEqualTo(new BigDecimal("1.01"));
    }

    @Test
    void acceptsZeroAmount() {
        assertThat(Money.of(BigDecimal.ZERO, EUR).amount()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void rejectsNegativeAmount() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("-0.01"), EUR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void rejectsNegativeAmountEvenIfItWouldRoundToZero() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("-0.001"), EUR))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullAmount() {
        assertThatThrownBy(() -> Money.of(null, EUR))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("amount");
    }

    @Test
    void rejectsNullCurrency() {
        assertThatThrownBy(() -> Money.of(BigDecimal.ONE, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("currency");
    }

    @Test
    void moneyWithSameAmountAndCurrencyIsEqual() {
        Money first = Money.of(new BigDecimal("42.50"), EUR);
        Money second = Money.of(new BigDecimal("42.50"), EUR);

        assertThat(first).isEqualTo(second);
        assertThat(first.hashCode()).isEqualTo(second.hashCode());
    }

    @Test
    void amountsWithDifferentScaleAreEqualAfterNormalization() {
        // BigDecimal itself treats these as different: equals compares scale too.
        assertThat(new BigDecimal("10")).isNotEqualTo(new BigDecimal("10.00"));

        Money fromScaleZero = Money.of(new BigDecimal("10"), EUR);
        Money fromScaleOne = Money.of(new BigDecimal("10.0"), EUR);
        Money fromScaleTwo = Money.of(new BigDecimal("10.00"), EUR);

        assertThat(fromScaleZero).isEqualTo(fromScaleOne).isEqualTo(fromScaleTwo);
        assertThat(fromScaleZero.hashCode()).isEqualTo(fromScaleTwo.hashCode());
    }

    @Test
    void moneyWithDifferentAmountIsNotEqual() {
        assertThat(Money.of(new BigDecimal("10.00"), EUR))
                .isNotEqualTo(Money.of(new BigDecimal("10.01"), EUR));
    }

    @Test
    void moneyWithDifferentCurrencyIsNotEqual() {
        assertThat(Money.of(new BigDecimal("10.00"), EUR))
                .isNotEqualTo(Money.of(new BigDecimal("10.00"), Currency.getInstance("USD")));
    }

    // --- add ---

    @Test
    void addsMoneyWithSameCurrency() {
        Money sum = Money.of(new BigDecimal("10.25"), EUR).add(Money.of(new BigDecimal("4.80"), EUR));

        assertThat(sum).isEqualTo(Money.of(new BigDecimal("15.05"), EUR));
    }

    @Test
    void rejectsAddingMoneyWithDifferentCurrency() {
        Money euro = Money.of(new BigDecimal("10.00"), EUR);
        Money dollar = Money.of(new BigDecimal("10.00"), USD);

        assertThatThrownBy(() -> euro.add(dollar))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency");
    }

    @Test
    void addDoesNotModifyOriginalMoney() {
        Money first = Money.of(new BigDecimal("10.00"), EUR);
        Money second = Money.of(new BigDecimal("2.50"), EUR);

        Money sum = first.add(second);

        assertThat(sum).isNotSameAs(first).isNotSameAs(second);
        assertThat(first).isEqualTo(Money.of(new BigDecimal("10.00"), EUR));
        assertThat(second).isEqualTo(Money.of(new BigDecimal("2.50"), EUR));
    }

    @Test
    void rejectsAddingNull() {
        Money money = Money.of(BigDecimal.ONE, EUR);

        assertThatThrownBy(() -> money.add(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("other");
    }

    // --- subtract ---

    @Test
    void subtractsMoneyWithSameCurrency() {
        Money difference = Money.of(new BigDecimal("10.00"), EUR).subtract(Money.of(new BigDecimal("3.45"), EUR));

        assertThat(difference).isEqualTo(Money.of(new BigDecimal("6.55"), EUR));
    }

    @Test
    void subtractingEqualAmountsResultsInZero() {
        Money money = Money.of(new BigDecimal("7.30"), EUR);

        assertThat(money.subtract(money)).isEqualTo(Money.of(BigDecimal.ZERO, EUR));
    }

    @Test
    void rejectsSubtractingMoneyWithDifferentCurrency() {
        Money euro = Money.of(new BigDecimal("10.00"), EUR);
        Money dollar = Money.of(new BigDecimal("1.00"), USD);

        assertThatThrownBy(() -> euro.subtract(dollar))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency");
    }

    @Test
    void rejectsSubtractionThatWouldResultInNegativeAmount() {
        Money small = Money.of(new BigDecimal("5.00"), EUR);
        Money large = Money.of(new BigDecimal("5.01"), EUR);

        assertThatThrownBy(() -> small.subtract(large))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void subtractDoesNotModifyOriginalMoney() {
        Money first = Money.of(new BigDecimal("10.00"), EUR);
        Money second = Money.of(new BigDecimal("2.50"), EUR);

        Money difference = first.subtract(second);

        assertThat(difference).isNotSameAs(first).isNotSameAs(second);
        assertThat(first).isEqualTo(Money.of(new BigDecimal("10.00"), EUR));
        assertThat(second).isEqualTo(Money.of(new BigDecimal("2.50"), EUR));
    }

    @Test
    void rejectsSubtractingNull() {
        Money money = Money.of(BigDecimal.ONE, EUR);

        assertThatThrownBy(() -> money.subtract(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("other");
    }
}
