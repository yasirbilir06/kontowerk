package de.kontower.kontower.account.infrastructure.iban;

import de.kontower.kontower.account.application.IbanGenerator;
import de.kontower.kontower.account.domain.Iban;
import java.util.Objects;

/**
 * {@link IbanGenerator} adapter implementing KontoWerk's deterministic numbering policy:
 * next serial from the {@link AccountNumberSequence} → account number (branch + serial)
 * → German IBAN with MOD-97 check digits.
 * <p>
 * This is a simulation. KontoWerk's bank code is fictional; the generated IBANs are
 * mathematically valid but are not real, assignable bank accounts.
 */
public class KontoWerkIbanGenerator implements IbanGenerator {

    private final AccountNumberSequence sequence;
    private final BankNumberingPolicy policy;

    public KontoWerkIbanGenerator(AccountNumberSequence sequence, BankNumberingPolicy policy) {
        this.sequence = Objects.requireNonNull(sequence, "sequence must not be null");
        this.policy = Objects.requireNonNull(policy, "policy must not be null");
    }

    /**
     * @throws IllegalStateException if the branch's account number range is exhausted
     */
    @Override
    public Iban generate() {
        String accountNumber = policy.accountNumber(sequence.nextValue());
        return GermanIbanCalculator.calculate(policy.bankCode(), accountNumber);
    }
}
