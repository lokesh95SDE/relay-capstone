package com.relay.backend.run.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.Instant;

@Entity
@Table(
        name = "step_executions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_run_execution_sequence",
                        columnNames = {"run_id", "execution_sequence"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_step_executions_run",
                        columnList = "run_id"
                )
        }
)
public class StepExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, length = 100)
    private String runId;

    @Column(name = "execution_sequence", nullable = false)
    private Integer executionSequence;

    @Column(name = "node_id", nullable = false, length = 100)
    private String nodeId;

    @Column(name = "node_type", nullable = false, length = 50)
    private String nodeType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StepExecutionStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input", columnDefinition = "jsonb")
    private JsonNode input;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "output", columnDefinition = "jsonb")
    private JsonNode output;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "error", columnDefinition = "jsonb")
    private JsonNode error;

    @Column(nullable = false)
    private Integer attempt;

    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Column(name = "tokens_prompt", nullable = false)
    private Integer tokensPrompt;

    @Column(name = "tokens_completion", nullable = false)
    private Integer tokensCompletion;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected StepExecution() {
    }

    public StepExecution(
            String runId,
            Integer executionSequence,
            String nodeId,
            String nodeType,
            JsonNode input,
            String idempotencyKey
    ) {
        this.runId = runId;
        this.executionSequence = executionSequence;
        this.nodeId = nodeId;
        this.nodeType = nodeType;
        this.input = copy(input);
        this.idempotencyKey = idempotencyKey;

        this.status = StepExecutionStatus.RUNNING;
        this.attempt = 1;
        this.tokensPrompt = 0;
        this.tokensCompletion = 0;

        this.createdAt = Instant.now();
        this.startedAt = Instant.now();
    }

    public void beginRetry(JsonNode input) {
        if (status == StepExecutionStatus.SUCCEEDED) {
            throw new IllegalStateException(
                    "A successful step cannot be executed again"
            );
        }

        this.attempt++;
        this.status = StepExecutionStatus.RUNNING;
        this.input = copy(input);
        this.output = null;
        this.error = null;
        this.finishedAt = null;
        this.startedAt = Instant.now();
    }

    public void markSucceeded(
            JsonNode output,
            int promptTokens,
            int completionTokens
    ) {
        validateTokens(promptTokens, completionTokens);

        this.output = copy(output);
        this.status = StepExecutionStatus.SUCCEEDED;
        this.tokensPrompt += promptTokens;
        this.tokensCompletion += completionTokens;

        finish();
    }

    public void markFailed(JsonNode error) {
        this.error = copy(error);
        this.status = StepExecutionStatus.FAILED;
        finish();
    }

    public void markWaiting() {
        this.status = StepExecutionStatus.WAITING;
    }

    private void finish() {
        this.finishedAt = Instant.now();

        if (this.startedAt != null) {
            this.durationMs = Duration.between(
                    this.startedAt,
                    this.finishedAt
            ).toMillis();
        }
    }

    private void validateTokens(int prompt, int completion) {
        if (prompt < 0 || completion < 0) {
            throw new IllegalArgumentException(
                    "Token counts cannot be negative"
            );
        }
    }

    private JsonNode copy(JsonNode value) {
        return value == null ? null : value.deepCopy();
    }

    public Long getId() {
        return id;
    }

    public String getRunId() {
        return runId;
    }

    public Integer getExecutionSequence() {
        return executionSequence;
    }

    public String getNodeId() {
        return nodeId;
    }

    public String getNodeType() {
        return nodeType;
    }

    public StepExecutionStatus getStatus() {
        return status;
    }

    public JsonNode getInput() {
        return copy(input);
    }

    public JsonNode getOutput() {
        return copy(output);
    }

    public JsonNode getError() {
        return copy(error);
    }

    public Integer getAttempt() {
        return attempt;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Integer getTokensPrompt() {
        return tokensPrompt;
    }

    public Integer getTokensCompletion() {
        return tokensCompletion;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}