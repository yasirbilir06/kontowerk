package de.kontower.kontower.support.postgres;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Full application test in the {@code postgres} profile against PostgreSQL in Docker
 * ({@link PostgresTestcontainersConfiguration}), with {@code MockMvc} available.
 * <p>
 * Every PostgreSQL test class uses exactly this configuration, so Spring's test context cache
 * gives them all the same application context and therefore one shared container. A test that
 * changed any of these settings would get its own context and start a second container.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@Import(PostgresTestcontainersConfiguration.class)
public @interface PostgresIntegrationTest {
}
