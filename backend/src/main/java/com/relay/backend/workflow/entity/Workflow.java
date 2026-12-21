
package com.relay.backend.workflow.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "workflows")
public class Workflow {

    @Id
    @Column(length = 100, nullable = false)
    private String id;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Transitional fields retained for compatibility.
    @Convert(converter = WorkflowStatusConverter.class)
    @Column(nullable = false, length = 30)
    private WorkflowStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode definition;

    @Column(name = "current_published_version")
    private Integer currentPublishedVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Workflow() {
    }

    public Workflow(
            String id,
            String name,
            String description,
            JsonNode definition
    ) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.definition = definition.deepCopy();
        this.status = WorkflowStatus.DRAFT;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void publishVersion(
            int versionNumber,
            JsonNode publishedDefinition
    ) {
        this.currentPublishedVersion = versionNumber;
        this.status = WorkflowStatus.PUBLISHED;
        this.definition = publishedDefinition.deepCopy();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public WorkflowStatus getStatus() {
        return status;
    }

    public JsonNode getDefinition() {
        return definition;
    }

    public Integer getCurrentPublishedVersion() {
        return currentPublishedVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
