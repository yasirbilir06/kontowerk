package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.application.TransactionRunner;
import de.kontower.kontower.account.infrastructure.iban.AccountNumberSequence;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * PostgreSQL persistence for the account module, active only in the {@code postgres} profile.
 * <p>
 * It lives in the persistence package so that its classes can stay package-private. It replaces
 * the in-memory {@code accountRepository}, {@code accountNumberSequence} and
 * {@code transactionRunner} beans of
 * {@code config.AccountConfiguration}, which are excluded in this profile; the bean names are
 * the same, so the two variants can never be registered together.
 * Spring Data creates {@link SpringDataAccountRepository} itself; the stateless mapper needs
 * no bean of its own.
 */
@Configuration(proxyBeanMethods = false)
@Profile("postgres")
class PostgresPersistenceConfiguration {

    @Bean
    AccountRepository accountRepository(SpringDataAccountRepository springDataAccountRepository) {
        return new JpaAccountRepositoryAdapter(springDataAccountRepository, new AccountJpaMapper());
    }

    /** Durable account numbers: the PostgreSQL sequence survives restarts and is shared by all instances. */
    @Bean
    AccountNumberSequence accountNumberSequence(JdbcClient jdbcClient) {
        return new JdbcAccountNumberSequence(jdbcClient);
    }

    /** Use-case transactions on the JPA transaction manager auto-configured by Spring Boot. */
    @Bean
    TransactionRunner transactionRunner(PlatformTransactionManager transactionManager) {
        return new SpringTransactionRunner(transactionManager);
    }
}
