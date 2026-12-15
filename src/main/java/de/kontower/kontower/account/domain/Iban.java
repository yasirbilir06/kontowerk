package de.kontower.kontower.account.domain;

import java.math.BigInteger;
import java.util.Locale;
import java.util.Objects;

/**
 * Immutable value object for a German IBAN.
 * <p>
 * The input is normalized (all whitespace removed, upper-cased with {@link Locale#ROOT})
 * and the normalized form is stored in {@link #value()}. A German IBAN consists of the
 * country code {@code DE} followed by exactly {@value #DIGIT_COUNT} digits (2 check digits
 * and the 18-digit BBAN), and must pass the ISO 13616 MOD-97 checksum.
 */
public record Iban(String value) {

    public static final String COUNTRY_CODE = "DE";
    public static final int GERMAN_IBAN_LENGTH = 22;

    private static final int DIGIT_COUNT = GERMAN_IBAN_LENGTH - COUNTRY_CODE.length();
    private static final BigInteger MODULUS = BigInteger.valueOf(97);
    private static final int VALID_REMAINDER = 1;
    private static final int REARRANGE_PREFIX_LENGTH = 4;

    public Iban {
        Objects.requireNonNull(value, "IBAN must not be null");
        value = normalize(value);
        validateFormat(value);
        validateChecksum(value);
    }

    public static Iban of(String value) {
        return new Iban(value);
    }

    private static String normalize(String raw) {
        StringBuilder normalized = new StringBuilder(raw.length());
        raw.codePoints()
                .filter(cp -> !Character.isWhitespace(cp) && !Character.isSpaceChar(cp))
                .forEach(normalized::appendCodePoint);
        return normalized.toString().toUpperCase(Locale.ROOT);
    }

    private static void validateFormat(String iban) {
        if (iban.isEmpty()) {
            throw new IllegalArgumentException("IBAN must not be blank");
        }
        if (!iban.startsWith(COUNTRY_CODE)) {
            throw new IllegalArgumentException(
                    "IBAN must start with country code " + COUNTRY_CODE + ": " + iban);
        }
        if (iban.length() != GERMAN_IBAN_LENGTH) {
            throw new IllegalArgumentException(
                    "German IBAN must have exactly " + GERMAN_IBAN_LENGTH
                            + " characters but had " + iban.length() + ": " + iban);
        }
        if (!containsOnlyAsciiDigits(iban.substring(COUNTRY_CODE.length()))) {
            throw new IllegalArgumentException(
                    "German IBAN must contain only digits after the country code: " + iban);
        }
    }

    private static boolean containsOnlyAsciiDigits(String s) {
        return s.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    private static void validateChecksum(String iban) {
        String rearranged = iban.substring(REARRANGE_PREFIX_LENGTH) + iban.substring(0, REARRANGE_PREFIX_LENGTH);
        BigInteger number = new BigInteger(toNumericString(rearranged));
        if (number.mod(MODULUS).intValue() != VALID_REMAINDER) {
            throw new IllegalArgumentException("IBAN has an invalid checksum: " + iban);
        }
    }

    /** Replaces each letter A..Z with its numeric value 10..35; digits stay as they are. */
    private static String toNumericString(String s) {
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
