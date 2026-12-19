package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import de.kontower.kontower.support.postgres.PostgresTestcontainersConfiguration;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Runs the real Flyway migrations from {@code db/migration} against PostgreSQL in Docker and
 * checks the resulting schema. Requires a running Docker daemon.
 */
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
@ActiveProfiles("postgres")
@Import(PostgresTestcontainersConfiguration.class)
class FlywayPostgresMigrationTest {

    @Autowired
    private PostgreSQLContainer postgres;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void dataSourceUsesTheDynamicallyAssignedContainerUrl() throws Exception {
        assertThat(postgres.isRunning()).isTrue();
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL()).isEqualTo(postgres.getJdbcUrl());
            assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
        }
    }

    @Test
    void flywayAppliedAllMigrationsSuccessfully() {
        List<String> versions = jdbc.sql("""
                        SELECT version FROM flyway_schema_history
                        WHERE success AND version IS NOT NULL
                        ORDER BY installed_rank""")
                .query(String.class)
                .list();

        assertThat(versions).containsExactly("1", "2");
    }

    @Test
    void accountTableExistsWithExpectedColumns() {
        List<String> columns = jdbc.sql("""
                        SELECT column_name FROM information_schema.columns
                        WHERE table_schema = current_schema() AND table_name = 'account'
                        ORDER BY ordinal_position""")
                .query(String.class)
                .list();

        assertThat(columns).containsExactly(
                "id", "customer_id", "iban", "balance_amount", "balance_currency", "status", "version");
    }

    @Test
    void accountNumberSequenceExistsWithConfiguredRange() {
        var sequence = jdbc.sql("""
                        SELECT start_value, minimum_value, maximum_value, increment, cycle_option
                        FROM information_schema.sequences
                        WHERE sequence_schema = current_schema()
                          AND sequence_name = 'account_number_serial_seq'""")
                .query((rs, row) -> List.of(
                        rs.getString("start_value"), rs.getString("minimum_value"),
                        rs.getString("maximum_value"), rs.getString("increment"),
                        rs.getString("cycle_option")))
                .single();

        assertThat(sequence).containsExactly("1", "1", "9999999", "1", "NO");
    }
}
