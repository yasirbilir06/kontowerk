package de.kontower.kontower.account.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class IbanTest {

    /** Public example IBAN (widely used in documentation), not a real personal account. */
    private static final String VALID_IBAN = "DE89370400440532013000";

    @Test
    void acceptsValidGermanIban() {
        Iban iban = Iban.of(VALID_IBAN);

        assertThat(iban.value()).isEqualTo(VALID_IBAN);
    }

    @Test
    void normalizesLowercaseInputToUppercase() {
        Iban iban = Iban.of("de89370400440532013000");

        assertThat(iban.value()).isEqualTo(VALID_IBAN);
    }

    @Test
    void removesSpacesFromPrintedFormat() {
        Iban iban = Iban.of("DE89 3704 0044 0532 0130 00");

        assertThat(iban.value()).isEqualTo(VALID_IBAN);
    }

    @Test
    void removesAllKindsOfWhitespace() {
        Iban iban = Iban.of("  de89\t3704\n0044 0532 0130 00  ");

        assertThat(iban.value()).isEqualTo(VALID_IBAN);
    }

    @Test
    void ibansWithSameNormalizedValueAreEqual() {
        assertThat(Iban.of("de89 3704 0044 0532 0130 00")).isEqualTo(Iban.of(VALID_IBAN));
    }

    @Test
    void rejectsNullInput() {
        assertThatThrownBy(() -> Iban.of(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("null");
    }

    @Test
    void rejectsBlankInput() {
        assertThatThrownBy(() -> Iban.of("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    void rejectsWrongCountryCode() {
        assertThatThrownBy(() -> Iban.of("FR89370400440532013000"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("country code DE");
    }

    @Test
    void rejectsIbanThatIsTooShort() {
        assertThatThrownBy(() -> Iban.of("DE8937040044053201300"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 22 characters");
    }

    @Test
    void rejectsIbanThatIsTooLong() {
        assertThatThrownBy(() -> Iban.of("DE893704004405320130000"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 22 characters");
    }

    @Test
    void rejectsNonDigitCharactersAfterCountryCode() {
        assertThatThrownBy(() -> Iban.of("DE89370400440532013A00"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only digits");
    }

    @Test
    void rejectsNonDigitCharactersInCheckDigits() {
        assertThatThrownBy(() -> Iban.of("DEX9370400440532013000"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only digits");
    }

    @Test
    void rejectsInvalidMod97Checksum() {
        // last digit of the account number changed: format is fine, checksum is not
        assertThatThrownBy(() -> Iban.of("DE89370400440532013001"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("checksum");
    }

    @Test
    void rejectsValidIbanWithAlteredCheckDigits() {
        assertThatThrownBy(() -> Iban.of("DE88370400440532013000"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("checksum");
    }
}
