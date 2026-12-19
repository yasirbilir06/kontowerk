package de.kontower.kontower.account.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.AccountStatus;
import de.kontower.kontower.support.postgres.PostgresIntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Checks the {@link AccountJpaEntity} mapping against the real Flyway schema on PostgreSQL.
 * <p>
 * Starting this context already proves that Hibernate's {@code ddl-auto=validate} accepts the
 * mapping. The tests use plain {@link EntityManager}s, one per transaction, so that every read
 * really comes from the database and not from the persistence context.
 * <p>
 * The database is shared with the other PostgreSQL tests, including the REST API test whose
 * accounts get IBANs from the KontoWerk generator (branch {@code 001}). The fixed IBANs here use
 * branch {@code 999}, which the generator never produces, so they cannot collide.
 */
@PostgresIntegrationTest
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
            em.persist(new AccountJpaEntity(id, customerId, "DE34100200309990000001",
                    new BigDecimal("12.50"), "EUR", AccountStatus.ACTIVE));
            return null;
        });

        AccountJpaEntity loaded = inTransaction(em -> em.find(AccountJpaEntity.class, id));

        assertThat(loaded.getId()).isEqualTo(id);
        assertThat(loaded.getCustomerId()).isEqualTo(customerId);
        assertThat(loaded.getIban()).isEqualTo("DE34100200309990000001");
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
            em.persist(new AccountJpaEntity(id, UUID.randomUUID(), "DE07100200309990000002",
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
