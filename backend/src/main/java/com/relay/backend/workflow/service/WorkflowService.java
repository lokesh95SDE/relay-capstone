package com.relay.backend.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.workflow.dto.WorkflowResponse;
import com.relay.backend.workflow.entity.Workflow;
import com.relay.backend.workflow.repository.WorkflowRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class WorkflowService {

    private final WorkflowRepository workflowRepository;

    public WorkflowService(WorkflowRepository workflowRepository) {
        this.workflowRepository = workflowRepository;
    }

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

        Workflow saved = workflowRepository.save(workflow);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<WorkflowResponse> getAllWorkflows() {

        return workflowRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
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
}