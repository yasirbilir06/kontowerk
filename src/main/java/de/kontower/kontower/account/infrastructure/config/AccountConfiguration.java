package de.kontower.kontower.account.infrastructure.config;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.application.GetAccountService;
import de.kontower.kontower.account.application.IbanGenerator;
import de.kontower.kontower.account.application.OpenAccountService;
import de.kontower.kontower.account.application.TransactionRunner;
import de.kontower.kontower.account.infrastructure.iban.AccountNumberSequence;
import de.kontower.kontower.account.infrastructure.iban.BankNumberingPolicy;
import de.kontower.kontower.account.infrastructure.iban.InMemoryAccountNumberSequence;
import de.kontower.kontower.account.infrastructure.iban.KontoWerkIbanGenerator;
import de.kontower.kontower.account.infrastructure.persistence.DirectTransactionRunner;
import de.kontower.kontower.account.infrastructure.persistence.InMemoryAccountRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Spring wiring for the account module. Domain and application classes stay free of
 * Spring annotations; they are instantiated here.
 * <p>
 * The {@link AccountRepository}, the {@link AccountNumberSequence} and the
 * {@link TransactionRunner} depend on the profile: the in-memory implementations below are used
 * unless the {@code postgres} profile is active, in which case
 * {@code persistence.PostgresPersistenceConfiguration} provides the JPA adapter, the PostgreSQL
 * sequence and Spring-managed transactions instead. The beans have the same names in both places, so the two
 * variants can never exist together.
 */
@Configuration(proxyBeanMethods = false)
public class AccountConfiguration {

    /** Fictional KontoWerk bank code (BLZ) used for simulation only; not a real assigned bank code. */
    static final String KONTOWERK_BANK_CODE = "10020030";
    static final String DEFAULT_BRANCH_CODE = "001";

    @Bean
    @Profile("!postgres")
    AccountRepository accountRepository() {
        return new InMemoryAccountRepository();
    }

    @Bean
    @Profile("!postgres")
    AccountNumberSequence accountNumberSequence() {
        return new InMemoryAccountNumberSequence();
    }

    @Bean
    @Profile("!postgres")
    TransactionRunner transactionRunner() {
        return new DirectTransactionRunner();
    }

    @Bean
    IbanGenerator ibanGenerator(AccountNumberSequence accountNumberSequence) {
        return new KontoWerkIbanGenerator(
                accountNumberSequence, new BankNumberingPolicy(KONTOWERK_BANK_CODE, DEFAULT_BRANCH_CODE));
    }

    @Bean
    OpenAccountService openAccountService(AccountRepository accountRepository, IbanGenerator ibanGenerator,
            TransactionRunner transactionRunner) {
        return new OpenAccountService(accountRepository, ibanGenerator, transactionRunner);
    }

    @Bean
    GetAccountService getAccountService(AccountRepository accountRepository, TransactionRunner transactionRunner) {
        return new GetAccountService(accountRepository, transactionRunner);
    }
}
