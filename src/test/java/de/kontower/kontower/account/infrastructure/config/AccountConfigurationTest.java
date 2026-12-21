package de.kontower.kontower.account.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.application.GetAccountService;
import de.kontower.kontower.account.application.IbanGenerator;
import de.kontower.kontower.account.application.OpenAccountService;
import de.kontower.kontower.account.application.TransactionRunner;
import de.kontower.kontower.account.domain.Account;
import de.kontower.kontower.account.infrastructure.iban.AccountNumberSequence;
import de.kontower.kontower.account.infrastructure.iban.InMemoryAccountNumberSequence;
import de.kontower.kontower.account.infrastructure.iban.KontoWerkIbanGenerator;
import de.kontower.kontower.account.infrastructure.persistence.DirectTransactionRunner;
import de.kontower.kontower.account.infrastructure.persistence.InMemoryAccountRepository;
import de.kontower.kontower.account.infrastructure.persistence.JpaAccountRepositoryAdapter;
import jakarta.persistence.EntityManagerFactory;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.repository.Repository;

@SpringBootTest
class AccountConfigurationTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private OpenAccountService openAccountService;

    @Test
    void wiresExactlyOneBeanPerAccountComponent() {
        assertThat(context.getBeansOfType(AccountRepository.class)).hasSize(1);
        assertThat(context.getBeansOfType(AccountNumberSequence.class)).hasSize(1);
        assertThat(context.getBeansOfType(TransactionRunner.class)).hasSize(1);
        assertThat(context.getBeansOfType(IbanGenerator.class)).hasSize(1);
        assertThat(context.getBeansOfType(OpenAccountService.class)).hasSize(1);
        assertThat(context.getBeansOfType(GetAccountService.class)).hasSize(1);
    }

    @Test
    void usesKontoWerkGeneratorAndInMemoryRepository() {
        assertThat(context.getBean(IbanGenerator.class)).isInstanceOf(KontoWerkIbanGenerator.class);
        assertThat(context.getBean(AccountRepository.class)).isInstanceOf(InMemoryAccountRepository.class);
        assertThat(context.getBean(AccountNumberSequence.class)).isInstanceOf(InMemoryAccountNumberSequence.class);
        assertThat(context.getBean(TransactionRunner.class)).isInstanceOf(DirectTransactionRunner.class);
    }

    @Test
    void defaultProfileStartsNoDatabaseInfrastructure() {
        assertThat(context.getEnvironment().getActiveProfiles()).isEmpty();
        assertThat(context.getBeansOfType(JpaAccountRepositoryAdapter.class)).isEmpty();
        assertThat(context.getBeanNamesForType(DataSource.class)).isEmpty();
        assertThat(context.getBeanNamesForType(Flyway.class)).isEmpty();
        assertThat(context.getBeanNamesForType(EntityManagerFactory.class)).isEmpty();
        assertThat(context.getBeanNamesForType(Repository.class)).isEmpty();
    }

    @Test
    void openedAccountGetsIbanWithKontoWerkBankCodeAndBranch() {
        // The Spring context (and its sequence) may be shared with other tests,
        // so only the structure is asserted here, not a specific serial number.
        Account account = openAccountService.openAccount(UUID.randomUUID());

        String iban = account.iban().value();
        assertThat(iban).hasSize(22).startsWith("DE");
        assertThat(iban.substring(4, 12)).isEqualTo(AccountConfiguration.KONTOWERK_BANK_CODE);
        assertThat(iban.substring(12, 15)).isEqualTo(AccountConfiguration.DEFAULT_BRANCH_CODE);
    }
}
