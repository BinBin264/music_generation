-- The file produced by the AI service, kept apart from the title so that a song can be renamed
ALTER TABLE musics ADD COLUMN file_name VARCHAR(260) NULL;
UPDATE musics SET file_name = CONCAT(title, '.midi') WHERE title <> 'Clone Title';

CREATE TABLE generation_jobs
(
    job_id          BINARY(16)   NOT NULL,
    user_id         BINARY(16)   NOT NULL,
    category_id     BIGINT       NOT NULL,
    type            VARCHAR(32)  NOT NULL,
    status          VARCHAR(16)  NOT NULL,
    idempotency_key VARCHAR(64)  NOT NULL,
    midi_name       VARCHAR(255) NULL,
    midi_content    MEDIUMBLOB   NULL,
    music_id        BIGINT       NULL,
    error_message   VARCHAR(255) NULL,
    created_at      DATETIME(6)  NOT NULL,
    started_at      DATETIME(6)  NULL,
    finished_at     DATETIME(6)  NULL,
    CONSTRAINT pk_generation_jobs PRIMARY KEY (job_id),
    CONSTRAINT uc_generation_jobs_key UNIQUE (user_id, idempotency_key),
    CONSTRAINT fk_generation_jobs_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_generation_jobs_category FOREIGN KEY (category_id) REFERENCES categories (category_id),
    CONSTRAINT fk_generation_jobs_music FOREIGN KEY (music_id) REFERENCES musics (music_id) ON DELETE SET NULL,
    INDEX ix_generation_jobs_status (status, created_at)
);

CREATE TABLE credit_accounts
(
    user_id BINARY(16) NOT NULL,
    balance INT        NOT NULL,
    CONSTRAINT pk_credit_accounts PRIMARY KEY (user_id),
    CONSTRAINT fk_credit_accounts_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT ck_credit_accounts_balance CHECK (balance >= 0)
);

-- The unique key allows one charge and one refund per job
CREATE TABLE credit_transactions
(
    transaction_id BIGINT AUTO_INCREMENT NOT NULL,
    user_id        BINARY(16)            NOT NULL,
    job_id         BINARY(16)            NULL,
    type           VARCHAR(16)           NOT NULL,
    amount         INT                   NOT NULL,
    created_at     DATETIME(6)           NOT NULL,
    CONSTRAINT pk_credit_transactions PRIMARY KEY (transaction_id),
    CONSTRAINT uc_credit_transactions_job UNIQUE (job_id, type),
    CONSTRAINT fk_credit_transactions_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_credit_transactions_job FOREIGN KEY (job_id) REFERENCES generation_jobs (job_id) ON DELETE CASCADE
);

-- Users who registered before credits existed get the same starting amount as new users
INSERT INTO credit_accounts (user_id, balance) SELECT user_id, 10 FROM users;
INSERT INTO credit_transactions (user_id, type, amount, created_at) SELECT user_id, 'SIGNUP', 10, NOW(6) FROM users;
