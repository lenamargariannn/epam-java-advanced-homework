CREATE TABLE app_user (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT app_user_email_lowercase CHECK (email = lower(email))
);

CREATE TABLE user_permission (
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    permission VARCHAR(32) NOT NULL CHECK (permission IN ('STANDARD')),
    PRIMARY KEY (user_id, permission)
);

-- The link token is never stored, only its SHA-256. The secret text is stored AES-256-GCM encrypted.
CREATE TABLE secret (
    token_hash BYTEA        PRIMARY KEY CHECK (octet_length(token_hash) = 32),
    nonce      BYTEA        NOT NULL CHECK (octet_length(nonce) = 12),
    ciphertext BYTEA        NOT NULL,
    created_by VARCHAR(254) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL
);

CREATE INDEX secret_expires_at ON secret (expires_at);
