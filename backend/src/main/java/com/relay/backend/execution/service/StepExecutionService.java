package com.relay.backend.execution.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.run.entity.StepExecution;
import com.relay.backend.run.entity.StepExecutionStatus;
import com.relay.backend.run.repository.StepExecutionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StepExecutionService {

    private final StepExecutionRepository repository;

    public StepExecutionService(
            StepExecutionRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional
    public StepExecution startStep(
            String runId,
            int sequence,
            String nodeId,
            String nodeType,
            JsonNode input,
            String idempotencyKey
    ) {
        if (sequence < 1) {
            throw new IllegalArgumentException(
                    "Execution sequence must be positive"
            );
        }

        StepExecution step = repository
                .findByRunIdAndExecutionSequence(runId, sequence)
                .orElse(null);

        if (step == null) {
            step = new StepExecution(
                    runId,
                    sequence,
                    nodeId,
                    nodeType,
                    input,
                    idempotencyKey
            );

            return repository.save(step);
        }

        if (!step.getNodeId().equals(nodeId)
                || !step.getNodeType().equals(nodeType)) {
            throw new IllegalStateException(
                    "Execution sequence is already assigned to another node"
            );
        }

        if (!java.util.Objects.equals(
                step.getIdempotencyKey(),
                idempotencyKey
        )) {
            throw new IllegalStateException(
                    "Idempotency key cannot change for an existing step"
            );
        }

        if (step.getStatus() == StepExecutionStatus.SUCCEEDED) {
            return step;
        }

        step.beginRetry(input);

        return repository.save(step);
    }

    @Transactional
    public StepExecution markSucceeded(
            Long stepId,
            JsonNode output,
            int promptTokens,
            int completionTokens
    ) {
        StepExecution step = getStepOrThrow(stepId);

        if (step.getStatus() != StepExecutionStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running steps can succeed"
            );
        }

        step.markSucceeded(
                output,
                promptTokens,
                completionTokens
        );

        return repository.save(step);
    }

    @Transactional
    public StepExecution markFailed(
            Long stepId,
            JsonNode error
    ) {
        StepExecution step = getStepOrThrow(stepId);

        if (step.getStatus() != StepExecutionStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running steps can fail"
            );
        }

        step.markFailed(error);

        return repository.save(step);
    }

    @Transactional
    public StepExecution markWaiting(Long stepId) {
        StepExecution step = getStepOrThrow(stepId);

        if (step.getStatus() != StepExecutionStatus.RUNNING) {
            throw new IllegalStateException(
                    "Only running steps can wait"
            );
        }

        step.markWaiting();

        return repository.save(step);
    }

    @Transactional(readOnly = true)
    public List<StepExecution> getStepsForRun(String runId) {
        return repository.findByRunIdOrderByExecutionSequenceAsc(runId);
    }

    @Transactional(readOnly = true)
    public StepExecution getStepOrThrow(Long stepId) {
        return repository.findById(stepId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Step execution not found: " + stepId
                ));
    }

    @Transactional(readOnly = true)
    public StepExecution getStepBySequence(
            String runId,
            int sequence
    ) {
        return repository.findByRunIdAndExecutionSequence(
                runId,
                sequence
        ).orElseThrow(() -> new IllegalArgumentException(
                "Step execution not found for run " + runId
                        + " and sequence " + sequence
        ));
    }
}