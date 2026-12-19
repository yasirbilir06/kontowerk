package de.kontower.kontower.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import de.kontower.kontower.account.application.AccountRepository;
import de.kontower.kontower.account.application.GetAccountService;
import de.kontower.kontower.account.application.OpenAccountService;
import de.kontower.kontower.account.infrastructure.persistence.InMemoryAccountRepository;
import de.kontower.kontower.account.infrastructure.persistence.JpaAccountRepositoryAdapter;
import de.kontower.kontower.support.postgres.PostgresIntegrationTest;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The whole account module in the {@code postgres} profile: Spring wiring, Flyway and the
 * REST API, backed by PostgreSQL in Docker.
 */
@PostgresIntegrationTest
class AccountApiPostgresTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void usesTheJpaAdapterAsTheOnlyAccountRepository() {
        Map<String, AccountRepository> repositories = context.getBeansOfType(AccountRepository.class);

        assertThat(repositories).containsOnlyKeys("accountRepository");
        assertThat(repositories.get("accountRepository")).isInstanceOf(JpaAccountRepositoryAdapter.class);
        assertThat(context.getBeansOfType(InMemoryAccountRepository.class)).isEmpty();
        assertThat(context.getBeansOfType(OpenAccountService.class)).hasSize(1);
        assertThat(context.getBeansOfType(GetAccountService.class)).hasSize(1);
    }

    @Test
    void flywayAppliedAllMigrations() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied).extracting(info -> info.getVersion().getVersion()).containsExactly("1", "2");
        assertThat(Arrays.stream(applied).map(MigrationInfo::getState)).containsOnly(MigrationState.SUCCESS);
    }

    @Test
    void accountOpenedViaPostIsStoredInPostgresAndReadableViaGet() throws Exception {
        UUID customerId = UUID.randomUUID();

        String created = mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"" + customerId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();
        String accountId = JsonPath.read(created, "$.accountId");
        String iban = JsonPath.read(created, "$.iban");

        mockMvc.perform(get("/accounts/{id}", accountId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(accountId))
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.iban").value(iban))
                .andExpect(jsonPath("$.balance").value(0.00))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        Map<String, Object> row = jdbc.sql("""
                        SELECT customer_id, iban, balance_amount, balance_currency, status, version
                        FROM account WHERE id = ?""")
                .param(UUID.fromString(accountId))
                .query()
                .singleRow();
        assertThat(row.get("customer_id")).isEqualTo(customerId);
        assertThat(row.get("iban")).isEqualTo(iban);
        assertThat((BigDecimal) row.get("balance_amount")).isEqualByComparingTo("0.00");
        assertThat(row.get("balance_currency")).isEqualTo("EUR");
        assertThat(row.get("status")).isEqualTo("ACTIVE");
        assertThat(row.get("version")).isEqualTo(0L);
    }

    @Test
    void unknownAccountStillReturns404() throws Exception {
        mockMvc.perform(get("/accounts/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
