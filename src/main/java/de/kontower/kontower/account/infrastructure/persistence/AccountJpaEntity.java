package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.domain.AccountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA mapping of the {@code account} table (Flyway migration {@code V1__create_account_table.sql}).
 * <p>
 * This is a persistence model, not the domain model: {@link de.kontower.kontower.account.domain.Account}
 * stays free of JPA. The class holds no business rules; the domain enforces them, and the
 * table's CHECK constraints guard against direct SQL. Flyway owns the schema, so the
 * {@code @Column} attributes document the existing columns and are checked by Hibernate's
 * {@code ddl-auto=validate}; they are never used to generate DDL.
 * <p>
 * Mapping notes:
 * <ul>
 *   <li>{@code id} is assigned by the application (the domain creates the UUID), so there is
 *       no {@code @GeneratedValue}.</li>
 *   <li>{@code Money} is stored as two columns, {@code balance_amount} and
 *       {@code balance_currency} (ISO 4217 code).</li>
 *   <li>{@code status} is stored by name, never by ordinal.</li>
 *   <li>{@code version} is managed by Hibernate for optimistic locking. It is {@code null} until
 *       the entity is first persisted, which is how Hibernate recognizes a new row; it then
 *       starts at 0 and is incremented on every update.</li>
 * </ul>
 * Uses field access (annotations on fields). The class is not final and has a protected no-arg
 * constructor, as JPA requires.
 */
@Entity
@Table(name = "account")
public class AccountJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "iban", nullable = false, updatable = false, length = 22)
    private String iban;

    @Column(name = "balance_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal balanceAmount;

    @Column(name = "balance_currency", nullable = false, length = 3)
    private String balanceCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private AccountStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /** Required by JPA; not for application code. */
    protected AccountJpaEntity() {
    }

    /**
     * Creates a new, not yet persisted row. {@code version} stays {@code null} until Hibernate
     * assigns it on persist.
     */
    public AccountJpaEntity(UUID id, UUID customerId, String iban, BigDecimal balanceAmount,
            String balanceCurrency, AccountStatus status) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.customerId = Objects.requireNonNull(customerId, "customerId must not be null");
        this.iban = Objects.requireNonNull(iban, "iban must not be null");
        this.balanceAmount = Objects.requireNonNull(balanceAmount, "balanceAmount must not be null");
        this.balanceCurrency = Objects.requireNonNull(balanceCurrency, "balanceCurrency must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getIban() {
        return iban;
    }

    public BigDecimal getBalanceAmount() {
        return balanceAmount;
    }

    public String getBalanceCurrency() {
        return balanceCurrency;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    /**
     * Copies the mutable state (balance and status) onto this managed row. Package-private:
     * only the persistence adapter changes rows. {@code id}, {@code customerId} and {@code iban}
     * never change, mirroring the domain.
     */
    void updateState(BigDecimal balanceAmount, String balanceCurrency, AccountStatus status) {
        this.balanceAmount = Objects.requireNonNull(balanceAmount, "balanceAmount must not be null");
        this.balanceCurrency = Objects.requireNonNull(balanceCurrency, "balanceCurrency must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    /** Identity is the application-assigned id, which is never null and never changes. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof AccountJpaEntity other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "AccountJpaEntity[id=" + id + ", status=" + status + ", version=" + version + "]";
    }
}
