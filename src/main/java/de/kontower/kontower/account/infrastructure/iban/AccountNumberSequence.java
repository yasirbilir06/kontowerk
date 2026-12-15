package de.kontower.kontower.account.infrastructure.iban;

/**
 * Source of serial numbers used to build account numbers.
 * <p>
 * Implementations must be atomic: every call returns a value that no other call, in any
 * thread, has returned or will return. The current implementation is in-memory; it will be
 * replaced by a database sequence (e.g. PostgreSQL {@code nextval}) once persistence exists.
 */
public interface AccountNumberSequence {

    /** Returns the next serial number; never returns the same value twice. */
    long nextValue();
}
