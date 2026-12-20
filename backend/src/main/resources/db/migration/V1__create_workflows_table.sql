
CREATE TABLE workflows (
    id VARCHAR(100) PRIMARY KEY,

    name VARCHAR(255) NOT NULL,

    description TEXT,

    status VARCHAR(30) NOT NULL,

    definition JSONB NOT NULL,

    created_at TIMESTAMP WITH TIME ZONE
        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP WITH TIME ZONE
        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_workflow_status
        CHECK (status IN ('draft', 'published'))
);

CREATE INDEX idx_workflows_status
    ON workflows(status);
