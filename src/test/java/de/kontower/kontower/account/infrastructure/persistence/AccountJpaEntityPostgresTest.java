package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.support.postgres.PostgresTestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * Checks the {@link AccountJpaEntity} mapping against the real Flyway schema on PostgreSQL.
 * <p>
 * Starting this context already proves that Hibernate's {@code ddl-auto=validate} accepts the
 * mapping. The tests use plain {@link EntityManager}s, one per transaction, so that every read
 * really comes from the database and not from the persistence context.
 */
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
@ActiveProfiles("postgres")
@Import(PostgresTestcontainersConfiguration.class)
class AccountJpaEntityPostgresTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void persistsAndReloadsAllColumns() {
        UUID id = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();

        inTransaction(em -> {
            em.persist(new AccountJpaEntity(id, customerId, "DE66100200300010000001",
                    new BigDecimal("12.50"), "EUR", AccountStatus.ACTIVE));
            return null;
        });

        AccountJpaEntity loaded = inTransaction(em -> em.find(AccountJpaEntity.class, id));

        assertThat(loaded.getId()).isEqualTo(id);
        assertThat(loaded.getCustomerId()).isEqualTo(customerId);
        assertThat(loaded.getIban()).isEqualTo("DE66100200300010000001");
        assertThat(loaded.getBalanceAmount()).isEqualByComparingTo("12.50");
        assertThat(loaded.getBalanceAmount().scale()).isEqualTo(2);
        assertThat(loaded.getBalanceCurrency()).isEqualTo("EUR");
        assertThat(loaded.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(loaded.getVersion()).isZero();
    }

    @Test
    void storesStatusByName() {
        UUID id = UUID.randomUUID();
        inTransaction(em -> {
            em.persist(new AccountJpaEntity(id, UUID.randomUUID(), "DE39100200300010000002",
                    BigDecimal.ZERO.setScale(2), "EUR", AccountStatus.FROZEN));
            return null;
        });

        String stored = jdbc.sql("SELECT status FROM account WHERE id = ?").param(id)
                .query(String.class).single();

        assertThat(stored).isEqualTo("FROZEN");
    }

    @Test
    void incrementsVersionOnUpdateAndRejectsStaleWrites() {
        UUID id = UUID.randomUUID();
        inTransaction(em -> {
            em.persist(new AccountJpaEntity(id, UUID.randomUUID(), "DE89370400440532013000",
                    new BigDecimal("100.00"), "EUR", AccountStatus.ACTIVE));
            return null;
        });

        AccountJpaEntity stale = inTransaction(em -> em.find(AccountJpaEntity.class, id));

        inTransaction(em -> {
            em.find(AccountJpaEntity.class, id).updateState(new BigDecimal("75.00"), "EUR", AccountStatus.ACTIVE);
            return null;
        });

        AccountJpaEntity updated = inTransaction(em -> em.find(AccountJpaEntity.class, id));
        assertThat(updated.getVersion()).isEqualTo(1L);
        assertThat(updated.getBalanceAmount()).isEqualByComparingTo("75.00");

        stale.updateState(new BigDecimal("50.00"), "EUR", AccountStatus.ACTIVE);
        assertThatThrownBy(() -> inTransaction(em -> em.merge(stale)))
                .isInstanceOf(OptimisticLockException.class);

        AccountJpaEntity afterConflict = inTransaction(em -> em.find(AccountJpaEntity.class, id));
        assertThat(afterConflict.getBalanceAmount()).isEqualByComparingTo("75.00");
        assertThat(afterConflict.getVersion()).isEqualTo(1L);
    }

    private <T> T inTransaction(Function<EntityManager, T> work) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            var tx = em.getTransaction();
            tx.begin();
            try {
                T result = work.apply(em);
                tx.commit();
                return result;
            } catch (RuntimeException e) {
                if (tx.isActive()) {
                    tx.rollback();
                }
                throw e;
            }
        }
    }
}
