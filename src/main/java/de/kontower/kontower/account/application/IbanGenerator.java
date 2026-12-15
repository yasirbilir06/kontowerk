package de.kontower.kontower.account.application;

import de.kontower.kontower.account.domain.Iban;

/**
 * Port for obtaining a new IBAN for an account that is being opened.
 * <p>
 * How account numbers are allocated and how the IBAN is derived is an infrastructure
 * concern; this layer only needs a new IBAN. The current adapter is a simulation with a
 * fictional bank code: a mathematically valid IBAN is not automatically an assignable
 * bank account.
 */
public interface IbanGenerator {

    /** Returns a new IBAN candidate. Uniqueness is checked by the caller. */
    Iban generate();
}
