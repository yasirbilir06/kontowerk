package de.kontower.kontower.account.infrastructure.config;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.application.GetAccountService;
import de.kontower.kontower.account.application.IbanGenerator;
import de.kontower.kontower.account.application.OpenAccountService;
import de.kontower.kontower.account.infrastructure.iban.AccountNumberSequence;
import de.kontower.kontower.account.infrastructure.iban.BankNumberingPolicy;
import de.kontower.kontower.account.infrastructure.iban.InMemoryAccountNumberSequence;
import de.kontower.kontower.account.infrastructure.iban.KontoWerkIbanGenerator;
import de.kontower.kontower.account.infrastructure.persistence.InMemoryAccountRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring wiring for the account module. Domain and application classes stay free of
 * Spring annotations; they are instantiated here.
 */
@Configuration(proxyBeanMethods = false)
public class AccountConfiguration {

    /** Fictional KontoWerk bank code (BLZ) used for simulation only; not a real assigned bank code. */
    static final String KONTOWERK_BANK_CODE = "10020030";
    static final String DEFAULT_BRANCH_CODE = "001";

    @Bean
    AccountRepository accountRepository() {
        return new InMemoryAccountRepository();
    }

    @Bean
    AccountNumberSequence accountNumberSequence() {
        return new InMemoryAccountNumberSequence();
    }

    @Bean
    IbanGenerator ibanGenerator(AccountNumberSequence accountNumberSequence) {
        return new KontoWerkIbanGenerator(
                accountNumberSequence, new BankNumberingPolicy(KONTOWERK_BANK_CODE, DEFAULT_BRANCH_CODE));
    }

    @Bean
    OpenAccountService openAccountService(AccountRepository accountRepository, IbanGenerator ibanGenerator) {
        return new OpenAccountService(accountRepository, ibanGenerator);
    }

    @Bean
    GetAccountService getAccountService(AccountRepository accountRepository) {
        return new GetAccountService(accountRepository);
    }
}
