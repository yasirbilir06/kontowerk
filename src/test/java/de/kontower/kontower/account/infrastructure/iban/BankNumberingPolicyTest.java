package de.kontower.kontower.account.infrastructure.iban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BankNumberingPolicyTest {

    /** Fictional KontoWerk configuration, not a real bank code. */
    private static final BankNumberingPolicy POLICY = new BankNumberingPolicy("10020030", "001");

    @Test
    void firstAccountNumberHasBranchCodeAndPaddedSerial() {
        assertThat(POLICY.accountNumber(1)).isEqualTo("0010000001");
    }

    @Test
    void accountNumbersFollowTheSerialSequentially() {
        assertThat(POLICY.accountNumber(2)).isEqualTo("0010000002");
        assertThat(POLICY.accountNumber(3)).isEqualTo("0010000003");
        assertThat(POLICY.accountNumber(1_234)).isEqualTo("0010001234");
    }

    @Test
    void accountNumberAlwaysHasExactlyTenDigits() {
        for (long serial : new long[] {1, 9, 10, 99_999, 1_000_000, BankNumberingPolicy.MAX_SERIAL}) {
            assertThat(POLICY.accountNumber(serial)).hasSize(10).containsOnlyDigits();
        }
    }

    @Test
    void accountNumberStartsWithConfiguredBranchCode() {
        BankNumberingPolicy otherBranch = new BankNumberingPolicy("10020030", "042");

        assertThat(otherBranch.accountNumber(7)).isEqualTo("0420000007");
    }

    @Test
    void lastSerialOfRangeIsAllowed() {
        assertThat(POLICY.accountNumber(9_999_999)).isEqualTo("0019999999");
    }

    @Test
    void serialBeyondSevenDigitRangeFailsSafely() {
        assertThatThrownBy(() -> POLICY.accountNumber(10_000_000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exhausted");
    }

    @Test
    void rejectsSerialBelowOne() {
        assertThatThrownBy(() -> POLICY.accountNumber(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidBankCode() {
        assertThatThrownBy(() -> new BankNumberingPolicy("1002003", "001"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bankCode");
        assertThatThrownBy(() -> new BankNumberingPolicy("1002003X", "001"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BankNumberingPolicy(null, "001"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsInvalidBranchCode() {
        assertThatThrownBy(() -> new BankNumberingPolicy("10020030", "01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("branchCode");
        assertThatThrownBy(() -> new BankNumberingPolicy("10020030", "0A1"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
