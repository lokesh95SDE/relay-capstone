
package com.relay.backend.run.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

//ddl-auto=validate doesn't create or update indexes (and Hibernate generally doesn't enforce index validation the way
// it does for columns and tables), adding indexes = ... to @Table won't actually create those indexes in your database.
// You still must define them in your Flyway SQL scripts—the annotation is just there to keep your Java code in sync as
// documentation (or if you ever generate a schema in tests).
@Entity
@Table(
        name = "runs",
        indexes = {
                @Index(name = "idx_runs_workflow_id",
                        columnList = "workflow_id"),
                @Index(name = "idx_runs_status",
                        columnList = "status"),
                @Index(name = "idx_runs_created_at",
                        columnList = "created_at"),
                @Index(name = "idx_runs_workflow_version",
                        columnList = "workflow_id, workflow_version")
        }
)
public class Run {

    @Id
    @Column(name = "run_id", length = 100, nullable = false)
    private String runId;

    @Column(name = "workflow_id", length = 100, nullable = false)
    private String workflowId;

    @Column(name = "workflow_version", nullable = false)
    private Integer workflowVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "definition_snapshot",
            nullable = false,
            columnDefinition = "jsonb")
    private JsonNode definitionSnapshot;

    @Convert(converter = RunStatusConverter.class)
    @Column(nullable = false, length = 30)
    private RunStatus status;

    @Convert(converter = TriggerTypeConverter.class)
    @Column(name = "trigger_type", nullable = false, length = 30)
    private TriggerType triggerType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input",
            nullable = false,
            columnDefinition = "jsonb")
    private JsonNode input;

    @Column(name = "current_node_id", length = 100)
    private String currentNodeId;

    @Column(name = "steps_executed", nullable = false)
    private Integer stepsExecuted;

    @Column(name = "ai_tokens_used", nullable = false)
    private Integer aiTokensUsed;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "error", columnDefinition = "jsonb")
    private JsonNode error;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected Run() {
        // Required by JPA
    }

    public Run(
            String runId,
            String workflowId,
            Integer workflowVersion,
            JsonNode definitionSnapshot,
            TriggerType triggerType,
            JsonNode input
    ) {
        this.runId = runId;
        this.workflowId = workflowId;
        this.workflowVersion = workflowVersion;
        this.definitionSnapshot = definitionSnapshot.deepCopy();
        this.triggerType = triggerType;
        this.input = input.deepCopy();

        this.status = RunStatus.QUEUED;
        this.stepsExecuted = 0;
        this.aiTokensUsed = 0;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public void markRunning() {
        if (status != RunStatus.QUEUED) {
            throw new IllegalStateException(
                    "Only queued runs can start"
            );
        }

        this.status = RunStatus.RUNNING;
        this.startedAt = Instant.now();
    }

    public void waitForApproval() {
        if (status != RunStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running runs can wait for approval"
            );
        }

        this.status = RunStatus.WAITING_APPROVAL;
    }

    public void markSucceeded() {
        if (status != RunStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running runs can succeed"
            );
        }

        this.status = RunStatus.SUCCEEDED;
        this.finishedAt = Instant.now();
    }

    public void markFailed(JsonNode error) {
        if (status != RunStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running runs can fail"
            );
        }

        this.status = RunStatus.FAILED;
        this.error = error == null ? null : error.deepCopy();
        this.finishedAt = Instant.now();
    }

    public void markCancelled() {
        if (status != RunStatus.QUEUED
                && status != RunStatus.RUNNING
                && status != RunStatus.WAITING_APPROVAL) {
            throw new IllegalStateException(
                    "Run cannot be cancelled from its current state"
            );
        }

        this.status = RunStatus.CANCELLED;
        this.finishedAt = Instant.now();
    }

    public void setCurrentNodeId(String currentNodeId) {
        this.currentNodeId = currentNodeId;
    }

    public void incrementStepsExecuted() {
        this.stepsExecuted++;
    }

    public void addAiTokensUsed(int tokens) {
        if (tokens < 0) {
            throw new IllegalArgumentException(
                    "Token count cannot be negative"
            );
        }

        this.aiTokensUsed += tokens;
    }

    public void requeueForRetry() {

        if (status != RunStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running runs can be requeued"
            );
        }

        this.status = RunStatus.QUEUED;
    }
    public String getRunId() {
        return runId;
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public Integer getWorkflowVersion() {
        return workflowVersion;
    }

    public JsonNode getDefinitionSnapshot() {
        return definitionSnapshot.deepCopy();
    }

    public RunStatus getStatus() {
        return status;
    }

    public TriggerType getTriggerType() {
        return triggerType;
    }

    public JsonNode getInput() {
        return input.deepCopy();
    }

    public String getCurrentNodeId() {
        return currentNodeId;
    }

    public Integer getStepsExecuted() {
        return stepsExecuted;
    }

    public Integer getAiTokensUsed() {
        return aiTokensUsed;
    }

    public JsonNode getError() {
        return error == null ? null : error.deepCopy();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }
}
