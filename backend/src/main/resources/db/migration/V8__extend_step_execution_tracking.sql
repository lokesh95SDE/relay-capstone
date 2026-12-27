ALTER TABLE step_executions
    ADD COLUMN attempt INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN idempotency_key VARCHAR(255),
    ADD COLUMN tokens_prompt INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN tokens_completion INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN duration_ms BIGINT;

ALTER TABLE step_executions
    ADD CONSTRAINT chk_step_execution_attempt
    CHECK (attempt >= 1);

ALTER TABLE step_executions
    ADD CONSTRAINT chk_step_execution_tokens
    CHECK (tokens_prompt >= 0 AND tokens_completion >= 0);

CREATE UNIQUE INDEX uq_step_execution_idempotency_key
    ON step_executions(idempotency_key)
    WHERE idempotency_key IS NOT NULL;