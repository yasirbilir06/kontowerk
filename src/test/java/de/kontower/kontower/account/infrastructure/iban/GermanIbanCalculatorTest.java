package de.kontower.kontower.account.infrastructure.iban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.Iban;
import org.junit.jupiter.api.Test;

class GermanIbanCalculatorTest {

    @Test
    void reproducesCheckDigitsOfPublicExampleIbans() {
        // Public documentation examples, used only to verify the algorithm.
        assertThat(GermanIbanCalculator.calculate("37040044", "0532013000").value())
                .isEqualTo("DE89370400440532013000");
        assertThat(GermanIbanCalculator.calculate("21050170", "0012345678").value())
                .isEqualTo("DE68210501700012345678");
    }

    @Test
    void calculatesKontoWerkIbanForFirstAccountNumber() {
        assertThat(GermanIbanCalculator.calculate("10020030", "0010000001").value())
                .isEqualTo("DE66100200300010000001");
    }

    @Test
    void checkDigitsArePaddedToTwoDigits() {
        String checkDigits = GermanIbanCalculator.checkDigits("100200300010000001");

        assertThat(checkDigits).hasSize(2).containsOnlyDigits().isEqualTo("66");
    }

    @Test
    void resultHasGermanIbanStructure() {
        String iban = GermanIbanCalculator.calculate("10020030", "0010000001").value();

        assertThat(iban).hasSize(22);
        assertThat(iban.substring(0, 2)).isEqualTo("DE");
        assertThat(iban.substring(2, 4)).containsOnlyDigits();
        assertThat(iban.substring(4, 12)).isEqualTo("10020030");
        assertThat(iban.substring(12)).isEqualTo("0010000001");
    }

    @Test
    void resultIsAcceptedByIbanValueObject() {
        Iban calculated = GermanIbanCalculator.calculate("10020030", "0019999999");

        assertThat(Iban.of(calculated.value())).isEqualTo(calculated);
    }

    @Test
    void rejectsInvalidBankCodeOrAccountNumber() {
        assertThatThrownBy(() -> GermanIbanCalculator.calculate("1002003", "0010000001"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bankCode");
        assertThatThrownBy(() -> GermanIbanCalculator.calculate("10020030", "001000001"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("accountNumber");
        assertThatThrownBy(() -> GermanIbanCalculator.calculate("10020030", "00100000A1"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
