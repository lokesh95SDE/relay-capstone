
CREATE TABLE runs (
    run_id VARCHAR(100) PRIMARY KEY,

    workflow_id VARCHAR(100) NOT NULL,
    workflow_version INTEGER NOT NULL,

    definition_snapshot JSONB NOT NULL,

    status VARCHAR(30) NOT NULL DEFAULT 'queued',

    trigger_type VARCHAR(30) NOT NULL,

    input JSONB NOT NULL DEFAULT '{}'::jsonb,

    current_node_id VARCHAR(100),

    steps_executed INTEGER NOT NULL DEFAULT 0,

    ai_tokens_used INTEGER NOT NULL DEFAULT 0,

    error JSONB,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    started_at TIMESTAMPTZ,

    finished_at TIMESTAMPTZ,

    CONSTRAINT fk_runs_workflow_version
        FOREIGN KEY (workflow_id, workflow_version)
        REFERENCES workflow_versions(workflow_id, version_number),

    CONSTRAINT chk_run_status
        CHECK (
            status IN (
                'queued',
                'running',
                'waiting_approval',
                'succeeded',
                'failed',
                'cancelled'
            )
        ),

    CONSTRAINT chk_run_trigger_type
        CHECK (
            trigger_type IN (
                'manual',
                'webhook',
                'schedule'
            )
        ),

    CONSTRAINT chk_run_steps_executed
        CHECK (steps_executed >= 0),

    CONSTRAINT chk_run_ai_tokens
        CHECK (ai_tokens_used >= 0)
);

CREATE INDEX idx_runs_workflow_id
    ON runs(workflow_id);

CREATE INDEX idx_runs_status
    ON runs(status);

CREATE INDEX idx_runs_created_at
    ON runs(created_at DESC);

CREATE INDEX idx_runs_workflow_version
    ON runs(workflow_id, workflow_version);
