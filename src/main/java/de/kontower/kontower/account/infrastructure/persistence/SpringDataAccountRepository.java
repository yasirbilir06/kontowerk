package de.kontower.kontower.account.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link AccountJpaEntity}.
 * <p>
 * This is an infrastructure detail, not the application port: the persistence adapter will
 * implement {@link de.kontower.kontower.account.application.AccountRepository} on top of it.
 * Package-private, because only that adapter in this package may use it.
 * <p>
 * {@link JpaRepository} already provides {@code findById} and {@code save}. The only addition
 * is {@link #existsByIban}, which Spring Data derives from the entity field {@code iban}.
 * It runs an existence query on the indexed {@code iban} column (unique constraint
 * {@code uk_account_iban}) and loads no entity.
 * <p>
 * Spring Data only creates this repository in the {@code postgres} profile; the default
 * profile excludes the JPA auto-configuration.
 */
interface SpringDataAccountRepository extends JpaRepository<AccountJpaEntity, UUID> {

    /**
     * Returns {@code true} if a row with exactly this IBAN exists. The value must be the
     * normalized form as stored, i.e. {@code Iban.value()}.
     */
    boolean existsByIban(String iban);
}
