
package com.relay.backend.workflow.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(
        name = "workflow_versions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_workflow_version",
                        columnNames = {"workflow_id", "version_number"}
                )
        }
)
public class WorkflowVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workflow_id", nullable = false)
    private Workflow workflow;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Convert(converter = WorkflowStatusConverter.class)
    @Column(nullable = false, length = 30)
    private WorkflowStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode definition;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected WorkflowVersion() {
        // Required by JPA
    }

    public WorkflowVersion(
            Workflow workflow,
            Integer versionNumber,
            JsonNode definition
    ) {
        this.workflow = workflow;
        this.versionNumber = versionNumber;
        this.definition = definition.deepCopy();
        this.status = WorkflowStatus.DRAFT;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public void updateDraftDefinition(JsonNode definition) {
        if (status != WorkflowStatus.DRAFT) {
            throw new IllegalStateException(
                    "Published workflow versions cannot be modified"
            );
        }

        this.definition = definition.deepCopy();
    }

    public void publish() {
        if (status != WorkflowStatus.DRAFT) {
            throw new IllegalStateException(
                    "Only Draft versions can be published"
            );
        }

        this.status = WorkflowStatus.PUBLISHED;
        this.publishedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Workflow getWorkflow() {
        return workflow;
    }

    public Integer getVersionNumber() {
        return versionNumber;
    }

    public WorkflowStatus getStatus() {
        return status;
    }

    public JsonNode getDefinition() {
        return definition;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
