package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.application.AccountRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * PostgreSQL persistence for the account module, active only in the {@code postgres} profile.
 * <p>
 * It lives in the persistence package so that {@link SpringDataAccountRepository} and
 * {@link AccountJpaMapper} can stay package-private. It replaces the in-memory
 * {@code accountRepository} bean of {@code config.AccountConfiguration}, which is excluded in
 * this profile; the bean name is the same, so the two can never be registered together.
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
}
