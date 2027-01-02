
package com.relay.backend.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.workflow.dto.WorkflowResponse;
import com.relay.backend.workflow.dto.WorkflowVersionResponse;
import com.relay.backend.workflow.entity.Workflow;
import com.relay.backend.workflow.entity.WorkflowStatus;
import com.relay.backend.workflow.entity.WorkflowVersion;
import com.relay.backend.workflow.repository.WorkflowRepository;
import com.relay.backend.workflow.repository.WorkflowVersionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.relay.backend.workflow.dto.WorkflowDetailResponse;

import java.util.List;

@Service
public class WorkflowService {

    private final WorkflowRepository workflowRepository;
    private final WorkflowVersionRepository versionRepository;
    private final WorkflowValidator workflowValidator;

    public WorkflowService(
            WorkflowRepository workflowRepository,
            WorkflowVersionRepository versionRepository,
            WorkflowValidator workflowValidator
    ) {
        this.workflowRepository = workflowRepository;
        this.versionRepository = versionRepository;
        this.workflowValidator = workflowValidator;
    }

    // CREATE WORKFLOW + INITIAL V1 DRAFT
    @Transactional
    public WorkflowResponse createWorkflow(JsonNode definition) {

        if (definition == null || !definition.isObject()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Workflow definition must be a JSON object"
            );
        }

        String id = getRequiredText(definition, "id");
        String name = getRequiredText(definition, "name");

        String description = definition.hasNonNull("description")
                ? definition.get("description").asText()
                : null;

        if (workflowRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Workflow already exists: " + id
            );
        }

        Workflow workflow = new Workflow(
                id,
                name,
                description,
                definition
        );

        Workflow savedWorkflow = workflowRepository.save(workflow);

        WorkflowVersion initialVersion = new WorkflowVersion(
                savedWorkflow,
                1,
                definition
        );

        versionRepository.save(initialVersion);

        return toResponse(savedWorkflow);
    }

    // LIST LOGICAL WORKFLOWS
    @Transactional(readOnly = true)
    public List<WorkflowResponse> getAllWorkflows() {

        return workflowRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // PUBLISH THE CURRENT DRAFT
    @Transactional
    public WorkflowResponse publishWorkflow(String workflowId) {

        Workflow workflow = getWorkflowForUpdate(workflowId);

        WorkflowVersion draft = versionRepository
                .findFirstByWorkflow_IdAndStatusOrderByVersionNumberDesc(
                        workflowId,
                        WorkflowStatus.DRAFT
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "No Draft version exists for workflow: " + workflowId
                ));

        // Validate the version being published, not the old
        // transitional definition on Workflow.
        workflowValidator.validate(draft.getDefinition());

        draft.publish();

        workflow.publishVersion(
                draft.getVersionNumber(),
                draft.getDefinition()
        );

        // Both changes are committed in the same transaction.
        versionRepository.save(draft);
        workflowRepository.save(workflow);

        return toResponse(workflow);
    }

    // START EDITING: CREATE A NEW DRAFT FROM LATEST PUBLISHED VERSION
    @Transactional
    public WorkflowVersionResponse createDraftVersion(String workflowId) {

        Workflow workflow = getWorkflowForUpdate(workflowId);

        // If a Draft already exists, retain and return it.
        WorkflowVersion existingDraft = versionRepository
                .findFirstByWorkflow_IdAndStatusOrderByVersionNumberDesc(
                        workflowId,
                        WorkflowStatus.DRAFT
                )
                .orElse(null);

        if (existingDraft != null) {
            return toVersionResponse(existingDraft);
        }

        if (workflow.getCurrentPublishedVersion() == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Workflow has no published version to edit"
            );
        }

        WorkflowVersion publishedVersion = versionRepository
                .findByWorkflow_IdAndVersionNumber(
                        workflowId,
                        workflow.getCurrentPublishedVersion()
                )
                .orElseThrow(() -> new IllegalStateException(
                        "Current published version was not found"
                ));

        Integer nextVersionNumber = versionRepository
                .findByWorkflow_IdOrderByVersionNumberAsc(workflowId)
                .stream()
                .map(WorkflowVersion::getVersionNumber)
                .max(Integer::compareTo)
                .orElse(0) + 1;

        WorkflowVersion newDraft = new WorkflowVersion(
                workflow,
                nextVersionNumber,
                publishedVersion.getDefinition()
        );

        WorkflowVersion savedDraft =
                versionRepository.save(newDraft);

        return toVersionResponse(savedDraft);
    }

    // SAVE CHANGES TO AN EXISTING DRAFT
    @Transactional
    public WorkflowVersionResponse updateDraftVersion(
            String workflowId,
            Integer versionNumber,
            JsonNode newDefinition
    ) {

        if (newDefinition == null || !newDefinition.isObject()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Workflow definition must be a JSON object"
            );
        }

        // Lock parent first. This serializes modifications and
        // publishing operations for this workflow.
        getWorkflowForUpdate(workflowId);

        WorkflowVersion draft = versionRepository
                .findByWorkflow_IdAndVersionNumber(
                        workflowId,
                        versionNumber
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Workflow version not found"
                ));

        if (draft.getStatus() != WorkflowStatus.DRAFT) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Published workflow versions cannot be modified"
            );
        }

        if (!workflowId.equals(
                newDefinition.path("id").asText())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Definition workflow ID does not match the requested workflow"
            );
        }

        draft.updateDraftDefinition(newDefinition);

        return toVersionResponse(draft);
    }

    @Transactional(readOnly = true)
    public WorkflowDetailResponse getWorkflowById(String workflowId) {

        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Workflow not found: " + workflowId
                ));

        return new WorkflowDetailResponse(
                workflow.getId(),
                workflow.getName(),
                workflow.getDescription(),
                workflow.getStatus().name(),
                workflow.getCurrentPublishedVersion(),
                workflow.getDefinition(),
                workflow.getCreatedAt(),
                workflow.getUpdatedAt()
        );
    }

    private Workflow getWorkflowForUpdate(String workflowId) {

        return workflowRepository.findByIdForUpdate(workflowId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Workflow not found: " + workflowId
                ));
    }

    private String getRequiredText(JsonNode definition, String field) {

        JsonNode value = definition.get(field);

        if (value == null || !value.isTextual()
                || value.asText().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Missing or invalid required field: " + field
            );
        }

        return value.asText();
    }

    private WorkflowResponse toResponse(Workflow workflow) {

        return new WorkflowResponse(
                workflow.getId(),
                workflow.getName(),
                workflow.getDescription(),
                workflow.getStatus(),
                workflow.getCreatedAt(),
                workflow.getUpdatedAt()
        );
    }

    private WorkflowVersionResponse toVersionResponse(
            WorkflowVersion version
    ) {

        return new WorkflowVersionResponse(
                version.getWorkflow().getId(),
                version.getVersionNumber(),
                version.getStatus(),
                version.getDefinition(),
                version.getCreatedAt(),
                version.getPublishedAt()
        );
    }
}
