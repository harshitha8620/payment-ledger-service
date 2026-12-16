CREATE TABLE accounts (
    id            VARCHAR(64) PRIMARY KEY,
    name          VARCHAR(200) NOT NULL,
    currency      VARCHAR(3)     NOT NULL,
    balance_minor BIGINT       NOT NULL DEFAULT 0,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL
);

CREATE TABLE payments (
    id               UUID         PRIMARY KEY,
    idempotency_key  VARCHAR(100) NOT NULL UNIQUE,
    request_hash     VARCHAR(64)    NOT NULL,
    payer_account_id VARCHAR(64) NOT NULL,
    payee_account_id VARCHAR(64) NOT NULL,
    amount_minor     BIGINT       NOT NULL CHECK (amount_minor > 0),
    currency         VARCHAR(3)     NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    reject_reason    VARCHAR(100),
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL
);

CREATE TABLE ledger_entries (
    id           BIGSERIAL    PRIMARY KEY,
    payment_id   UUID         REFERENCES payments (id),
    account_id   VARCHAR(64) NOT NULL REFERENCES accounts (id),
    direction    VARCHAR(6)   NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount_minor BIGINT       NOT NULL CHECK (amount_minor > 0),
    description  VARCHAR(200) NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_ledger_entries_account ON ledger_entries (account_id);
-- A payment can only ever produce one debit and one credit
CREATE UNIQUE INDEX uq_ledger_entries_payment_direction ON ledger_entries (payment_id, direction) WHERE payment_id IS NOT NULL;

CREATE TABLE outbox_events (
    id           UUID         PRIMARY KEY,
    topic        VARCHAR(200) NOT NULL,
    message_key  VARCHAR(200) NOT NULL,
    payload      TEXT         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    published_at TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unpublished ON outbox_events (created_at) WHERE published_at IS NULL;

CREATE TABLE processed_events (
    event_id     UUID        PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE dead_letters (
    id             BIGSERIAL    PRIMARY KEY,
    original_topic VARCHAR(200) NOT NULL,
    message_key    VARCHAR(200),
    payload        TEXT         NOT NULL,
    error_message  TEXT,
    created_at     TIMESTAMPTZ  NOT NULL,
    replayed_at    TIMESTAMPTZ
);

CREATE TABLE reconciliation_runs (
    id               BIGSERIAL   PRIMARY KEY,
    started_at       TIMESTAMPTZ NOT NULL,
    finished_at      TIMESTAMPTZ,
    accounts_checked INT         NOT NULL DEFAULT 0,
    breaks_found     INT         NOT NULL DEFAULT 0
);

CREATE TABLE reconciliation_breaks (
    id                   BIGSERIAL   PRIMARY KEY,
    run_id               BIGINT      NOT NULL REFERENCES reconciliation_runs (id),
    account_id           VARCHAR(64)NOT NULL,
    stored_balance_minor BIGINT      NOT NULL,
    ledger_balance_minor BIGINT      NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL
);
