package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.account.domain.Iban;
import de.kontower.kontower.account.domain.Money;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Pure unit tests: no Spring context, no database. */
class AccountJpaMapperTest {

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final String IBAN = "DE89370400440532013000";

    private final AccountJpaMapper mapper = new AccountJpaMapper();

    private final UUID id = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();

    @Test
    void toEntityMapsAllFields() {
        Account account = new Account(id, customerId, Iban.of(IBAN),
                Money.of(new BigDecimal("1234.50"), EUR), AccountStatus.ACTIVE);

        AccountJpaEntity entity = mapper.toEntity(account);

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getCustomerId()).isEqualTo(customerId);
        assertThat(entity.getIban()).isEqualTo(IBAN);
        assertThat(entity.getBalanceAmount()).isEqualTo(new BigDecimal("1234.50"));
        assertThat(entity.getBalanceCurrency()).isEqualTo("EUR");
        assertThat(entity.getStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void toEntityLeavesVersionToPersistence() {
        Account account = new Account(id, customerId, Iban.of(IBAN), Money.of(BigDecimal.ZERO, EUR),
                AccountStatus.ACTIVE);

        assertThat(mapper.toEntity(account).getVersion()).isNull();
    }

    @Test
    void toEntityStoresTheNormalizedIbanValue() {
        Account account = new Account(id, customerId, Iban.of("de89 3704 0044 0532 0130 00"),
                Money.of(BigDecimal.ZERO, EUR), AccountStatus.ACTIVE);

        assertThat(mapper.toEntity(account).getIban()).isEqualTo(IBAN);
    }

    @Test
    void toDomainMapsAllFields() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, IBAN, new BigDecimal("99.99"), "EUR",
                AccountStatus.FROZEN);

        Account account = mapper.toDomain(entity);

        assertThat(account.id()).isEqualTo(id);
        assertThat(account.customerId()).isEqualTo(customerId);
        assertThat(account.iban()).isEqualTo(Iban.of(IBAN));
        assertThat(account.balance()).isEqualTo(Money.of(new BigDecimal("99.99"), EUR));
        assertThat(account.status()).isEqualTo(AccountStatus.FROZEN);
    }

    @Test
    void toDomainConvertsTheCurrencyCodeToEur() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, IBAN, BigDecimal.TEN, "EUR",
                AccountStatus.ACTIVE);

        Currency currency = mapper.toDomain(entity).balance().currency();

        assertThat(currency).isSameAs(EUR);
        assertThat(currency.getCurrencyCode()).isEqualTo("EUR");
    }

    @Test
    void toDomainBuildsTheIbanValueObject() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, IBAN, BigDecimal.ZERO, "EUR",
                AccountStatus.ACTIVE);

        Iban iban = mapper.toDomain(entity).iban();

        assertThat(iban).isInstanceOf(Iban.class);
        assertThat(iban.value()).isEqualTo(IBAN);
    }

    @Test
    void toDomainNormalizesTheAmountThroughMoney() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, IBAN, new BigDecimal("7.5"), "EUR",
                AccountStatus.ACTIVE);

        BigDecimal amount = mapper.toDomain(entity).balance().amount();

        assertThat(amount).isEqualTo(new BigDecimal("7.50"));
        assertThat(amount.scale()).isEqualTo(Money.SCALE);
    }

    @ParameterizedTest
    @EnumSource(AccountStatus.class)
    void roundTripPreservesEveryStatus(AccountStatus status) {
        Account original = new Account(id, customerId, Iban.of(IBAN), Money.of(BigDecimal.ZERO, EUR), status);

        Account restored = mapper.toDomain(mapper.toEntity(original));

        assertThat(restored.id()).isEqualTo(original.id());
        assertThat(restored.customerId()).isEqualTo(original.customerId());
        assertThat(restored.iban()).isEqualTo(original.iban());
        assertThat(restored.balance()).isEqualTo(original.balance());
        assertThat(restored.status()).isEqualTo(status);
    }

    // --- null input ---

    @Test
    void toEntityRejectsNull() {
        assertThatThrownBy(() -> mapper.toEntity(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("account must not be null");
    }

    @Test
    void toDomainRejectsNull() {
        assertThatThrownBy(() -> mapper.toDomain(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("entity must not be null");
    }

    @Test
    void toDomainRejectsAnEntityWithoutValues() {
        AccountJpaEntity empty = new AccountJpaEntity(); // JPA constructor, all fields null

        assertThatThrownBy(() -> mapper.toDomain(empty))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("balanceCurrency must not be null");
    }

    // --- domain validation is not bypassed ---

    @Test
    void toDomainRejectsAStoredIbanWithAnInvalidChecksum() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, "DE00370400440532013000", BigDecimal.ZERO,
                "EUR", AccountStatus.ACTIVE);

        assertThatThrownBy(() -> mapper.toDomain(entity)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toDomainRejectsAnUnknownCurrencyCode() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, IBAN, BigDecimal.ZERO, "ABC",
                AccountStatus.ACTIVE);

        assertThatThrownBy(() -> mapper.toDomain(entity)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toDomainRejectsANegativeStoredAmount() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, IBAN, new BigDecimal("-0.01"), "EUR",
                AccountStatus.ACTIVE);

        assertThatThrownBy(() -> mapper.toDomain(entity)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toDomainRejectsAClosedAccountWithABalance() {
        AccountJpaEntity entity = new AccountJpaEntity(id, customerId, IBAN, BigDecimal.ONE, "EUR",
                AccountStatus.CLOSED);

        assertThatThrownBy(() -> mapper.toDomain(entity))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a CLOSED account must have a zero balance");
    }
}
