package de.kontower.kontower.account.infrastructure.iban;

import java.util.Locale;
import java.util.Objects;

/**
 * KontoWerk account-numbering policy.
 * <p>
 * An account number has {@value #ACCOUNT_NUMBER_LENGTH} digits:
 * {@value #BRANCH_CODE_LENGTH}-digit branch code + {@value #SERIAL_LENGTH}-digit serial number,
 * e.g. branch {@code 001} and serial {@code 1} give {@code 0010000001}.
 * The bank code (BLZ) is used together with the account number to build the IBAN.
 *
 * @param bankCode   8-digit bank code (BLZ); KontoWerk's BLZ is fictional
 * @param branchCode 3-digit branch code
 */
public record BankNumberingPolicy(String bankCode, String branchCode) {

    public static final int BANK_CODE_LENGTH = 8;
    public static final int BRANCH_CODE_LENGTH = 3;
    public static final int SERIAL_LENGTH = 7;
    public static final int ACCOUNT_NUMBER_LENGTH = BRANCH_CODE_LENGTH + SERIAL_LENGTH;
    public static final long MAX_SERIAL = 9_999_999L;

    public BankNumberingPolicy {
        requireDigits(bankCode, BANK_CODE_LENGTH, "bankCode");
        requireDigits(branchCode, BRANCH_CODE_LENGTH, "branchCode");
    }

    /**
     * Builds the account number for the given serial number.
     *
     * @throws IllegalArgumentException if {@code serial} is less than 1
     * @throws IllegalStateException    if {@code serial} exceeds {@value #MAX_SERIAL},
     *                                  i.e. the branch's number range is exhausted
     */
    public String accountNumber(long serial) {
        if (serial < 1) {
            throw new IllegalArgumentException("serial must be at least 1 but was " + serial);
        }
        if (serial > MAX_SERIAL) {
            throw new IllegalStateException(
                    "account number range of branch " + branchCode + " is exhausted (max serial "
                            + MAX_SERIAL + ", requested " + serial + ")");
        }
        // Locale.ROOT guarantees ASCII digits regardless of the default locale.
        return branchCode + String.format(Locale.ROOT, "%0" + SERIAL_LENGTH + "d", serial);
    }

    static void requireDigits(String value, int length, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.length() != length || !value.chars().allMatch(c -> c >= '0' && c <= '9')) {
            throw new IllegalArgumentException(name + " must consist of exactly " + length + " digits: " + value);
        }
    }
}
