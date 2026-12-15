package de.kontower.kontower.account.infrastructure.iban;

import de.kontower.kontower.account.domain.Iban;
import java.math.BigInteger;
import java.util.Locale;

/**
 * Builds a German IBAN from a bank code (BLZ) and an account number.
 * <p>
 * Structure: {@code DE} + 2 check digits + 8-digit BLZ + 10-digit account number.
 * Check digits (ISO 13616, MOD-97):
 * <ol>
 *   <li>BBAN = BLZ + account number</li>
 *   <li>append the country code and placeholder check digits {@code 00}: {@code BBAN + "DE00"}</li>
 *   <li>replace letters with numbers (A=10 ... Z=35): {@code DE} becomes {@code 1314}</li>
 *   <li>check digits = 98 - (number mod 97), padded to two digits</li>
 * </ol>
 * Validation of the result is left to the {@link Iban} value object.
 */
final class GermanIbanCalculator {

    private static final String COUNTRY_CODE = Iban.COUNTRY_CODE;
    private static final String PLACEHOLDER_CHECK_DIGITS = "00";
    private static final BigInteger MODULUS = BigInteger.valueOf(97);
    private static final int CHECK_DIGIT_BASE = 98;

    private GermanIbanCalculator() {
    }

    static Iban calculate(String bankCode, String accountNumber) {
        BankNumberingPolicy.requireDigits(bankCode, BankNumberingPolicy.BANK_CODE_LENGTH, "bankCode");
        BankNumberingPolicy.requireDigits(accountNumber, BankNumberingPolicy.ACCOUNT_NUMBER_LENGTH, "accountNumber");

        String bban = bankCode + accountNumber;
        return Iban.of(COUNTRY_CODE + checkDigits(bban) + bban);
    }

    static String checkDigits(String bban) {
        String rearranged = bban + COUNTRY_CODE + PLACEHOLDER_CHECK_DIGITS;
        int remainder = new BigInteger(lettersToDigits(rearranged)).mod(MODULUS).intValue();
        return String.format(Locale.ROOT, "%02d", CHECK_DIGIT_BASE - remainder);
    }

    /** Replaces each letter A..Z with its numeric value 10..35; digits stay as they are. */
    private static String lettersToDigits(String s) {
        StringBuilder digits = new StringBuilder(s.length() + 2);
        for (char c : s.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                digits.append(c - 'A' + 10);
            } else {
                digits.append(c);
            }
        }
        return digits.toString();
    }
}
