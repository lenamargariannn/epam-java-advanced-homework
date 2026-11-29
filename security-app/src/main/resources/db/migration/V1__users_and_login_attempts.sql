CREATE TABLE app_user (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,
    -- DelegatingPasswordEncoder format: {bcrypt}$2a$12$<22-char salt><31-char hash>
    password_hash VARCHAR(100) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT app_user_email_lowercase CHECK (email = lower(email))
);

CREATE TABLE user_permission (
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    permission VARCHAR(32) NOT NULL CHECK (permission IN ('VIEW_INFO', 'VIEW_ADMIN')),
    PRIMARY KEY (user_id, permission)
);

-- One row per email that has failed a login, whether or not a user with that email exists.
CREATE TABLE login_attempt (
    email           VARCHAR(254) PRIMARY KEY,
    failed_count    INT          NOT NULL,
    last_failure_at TIMESTAMPTZ  NOT NULL,
    blocked_until   TIMESTAMPTZ
);

CREATE INDEX login_attempt_blocked_until ON login_attempt (blocked_until) WHERE blocked_until IS NOT NULL;
