package de.kontower.kontower.account.infrastructure.persistence;

import de.kontower.kontower.account.infrastructure.iban.AccountNumberSequence;
import java.sql.SQLException;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * {@link AccountNumberSequence} backed by the PostgreSQL sequence {@value #ACCOUNT_NUMBER_SEQUENCE}
 * (Flyway migration {@code V2__create_account_number_sequence.sql}).
 * <p>
 * {@code nextval} is atomic across threads, application instances and restarts, so a serial
 * number is never handed out twice, unlike {@code InMemoryAccountNumberSequence}, which starts
 * again at 1 on every start. {@code nextval} is not transactional: a value taken by a request
 * that later fails is not returned, which leaves a gap. Gaps are acceptable for account numbers.
 * <p>
 * The sequence is {@code NO CYCLE} with {@code MAXVALUE 9999999} ({@code BankNumberingPolicy.MAX_SERIAL}).
 * When it is exhausted, PostgreSQL refuses {@code nextval}; this is reported as
 * {@link IllegalStateException}, like the exhausted number range in {@code BankNumberingPolicy}.
 * Other database errors are not translated.
 */
class JdbcAccountNumberSequence implements AccountNumberSequence {

    static final String ACCOUNT_NUMBER_SEQUENCE = "account_number_serial_seq";

    /** PostgreSQL SQLSTATE {@code sequence_generator_limit_exceeded}. */
    private static final String SEQUENCE_LIMIT_EXCEEDED = "2200H";

    /** The name is put into SQL, so only plain lower-case identifiers are accepted. */
    private static final Pattern SEQUENCE_NAME = Pattern.compile("[a-z_][a-z0-9_]*");

    private final JdbcClient jdbc;
    private final String sequenceName;
    private final String nextValueSql;

    JdbcAccountNumberSequence(JdbcClient jdbc) {
        this(jdbc, ACCOUNT_NUMBER_SEQUENCE);
    }

    /** For tests that need a sequence of their own, e.g. to exhaust it. */
    JdbcAccountNumberSequence(JdbcClient jdbc, String sequenceName) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc must not be null");
        Objects.requireNonNull(sequenceName, "sequenceName must not be null");
        if (!SEQUENCE_NAME.matcher(sequenceName).matches()) {
            throw new IllegalArgumentException("invalid sequence name: " + sequenceName);
        }
        this.sequenceName = sequenceName;
        this.nextValueSql = "SELECT nextval('" + sequenceName + "')";
    }

    @Override
    public long nextValue() {
        try {
            return jdbc.sql(nextValueSql).query(Long.class).single();
        } catch (DataAccessException e) {
            if (hasSqlState(e, SEQUENCE_LIMIT_EXCEEDED)) {
                throw new IllegalStateException("account number sequence " + sequenceName + " is exhausted", e);
            }
            throw e;
        }
    }

    private static boolean hasSqlState(Throwable e, String sqlState) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sqlState.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
