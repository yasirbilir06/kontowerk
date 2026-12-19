package de.kontower.kontower.support.postgres;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Reusable test configuration that runs a real PostgreSQL server in Docker.
 *
 * <p>Import it into a Spring Boot test together with the {@code postgres} profile:
 *
 * <pre>{@code
 * @SpringBootTest
 * @ActiveProfiles("postgres")
 * @Import(PostgresTestcontainersConfiguration.class)
 * }</pre>
 *
 * <p>{@link ServiceConnection} makes Spring Boot use the container's dynamically assigned JDBC
 * URL, username and password for the DataSource and Flyway, so no database credentials are
 * hard-coded and the {@code KONTOWER_DB_*} environment variables are not needed in tests.
 * The container is a Spring bean: it starts with the application context, is shared by every
 * test class that reuses the same cached context, and stops when that context closes.
 *
 * <p>The official {@code postgres} image is multi-architecture, so it runs natively on
 * Apple Silicon (arm64) as well as on x86_64 CI machines.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainersConfiguration {

    /** Pinned major version, so schema tests are reproducible. */
    static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:17-alpine");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(POSTGRES_IMAGE);
    }
}
