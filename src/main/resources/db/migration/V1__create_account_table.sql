-- Account aggregate (account.domain.Account).
-- Money is stored as amount + ISO 4217 currency code; amounts always have scale 2
-- (Money normalizes with HALF_EVEN before they reach the database).
-- The CHECK constraints mirror the domain invariants so that direct SQL cannot violate them.

CREATE TABLE account (
    id               UUID          NOT NULL,
    customer_id      UUID          NOT NULL,
    iban             VARCHAR(22)   NOT NULL,
    balance_amount   NUMERIC(19,2) NOT NULL,
    balance_currency VARCHAR(3)    NOT NULL,
    status           VARCHAR(16)   NOT NULL,
    version          BIGINT        NOT NULL,

    CONSTRAINT pk_account                 PRIMARY KEY (id),
    CONSTRAINT uk_account_iban            UNIQUE (iban),
    CONSTRAINT ck_account_iban_format     CHECK (iban ~ '^DE[0-9]{20}$'),
    CONSTRAINT ck_account_balance_nonneg  CHECK (balance_amount >= 0),
    CONSTRAINT ck_account_currency_format CHECK (balance_currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_account_status          CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    CONSTRAINT ck_account_closed_zero     CHECK (status <> 'CLOSED' OR balance_amount = 0)
);

-- No foreign key yet: the customer module does not exist.
CREATE INDEX ix_account_customer_id ON account (customer_id);
