
package com.relay.backend.run.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.relay.backend.run.dto.CreateRunRequest;
import com.relay.backend.run.dto.RunResponse;
import com.relay.backend.run.dto.RunTraceResponse;
import com.relay.backend.run.dto.StepTraceResponse;
import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.entity.StepExecution;
import com.relay.backend.run.entity.TriggerType;
import com.relay.backend.run.repository.QueueJobRepository;
import com.relay.backend.run.repository.RunRepository;
import com.relay.backend.run.repository.StepExecutionRepository;
import com.relay.backend.workflow.entity.Workflow;
import com.relay.backend.workflow.entity.WorkflowStatus;
import com.relay.backend.workflow.entity.WorkflowVersion;
import com.relay.backend.workflow.repository.WorkflowRepository;
import com.relay.backend.workflow.repository.WorkflowVersionRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.relay.backend.run.entity.QueueJob;
import java.util.List;
import java.util.UUID;

@Service
public class RunService {

    private final QueueJobRepository queueJobRepository;
    private final RunRepository runRepository;
    private final StepExecutionRepository stepExecutionRepository;
    private final WorkflowRepository workflowRepository;
    private final WorkflowVersionRepository versionRepository;

    public RunService(
            QueueJobRepository queueJobRepository,
            RunRepository runRepository,
            StepExecutionRepository stepExecutionRepository,
            WorkflowRepository workflowRepository,
            WorkflowVersionRepository versionRepository
    ) {
        this.queueJobRepository = queueJobRepository;
        this.runRepository = runRepository;
        this.stepExecutionRepository = stepExecutionRepository;
        this.workflowRepository = workflowRepository;
        this.versionRepository = versionRepository;
    }

    @Transactional
    public RunResponse createRun(
            String workflowId,
            CreateRunRequest request
    ) {

        // 1. Lock the workflow to coordinate with publishing.
        Workflow workflow = workflowRepository
                .findByIdForUpdate(workflowId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Workflow not found: " + workflowId
                ));

        // 2. Find the current published version.
        Integer publishedVersion =
                workflow.getCurrentPublishedVersion();

        if (publishedVersion == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Workflow has no published version"
            );
        }

        // 3. Retrieve the exact published version.
        WorkflowVersion version = versionRepository
                .findByWorkflow_IdAndVersionNumber(
                        workflowId,
                        publishedVersion
                )
                .orElseThrow(() -> new IllegalStateException(
                        "Current published version does not exist"
                ));

        if (version.getStatus() != WorkflowStatus.PUBLISHED) {
            throw new IllegalStateException(
                    "Current workflow version is not published"
            );
        }

        // 4. Normalize and validate input.
        JsonNode input = request == null || request.input() == null
                ? JsonNodeFactory.instance.objectNode()
                : request.input();

        if (!input.isObject()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Run input must be a JSON object"
            );
        }

        // 5. Generate a unique Run ID.
        String runId = "run_" + UUID.randomUUID();

        // 6. Capture an independent definition snapshot.
        Run run = new Run(
                runId,
                workflowId,
                version.getVersionNumber(),
                version.getDefinition(),
                TriggerType.MANUAL,
                input
        );

        // 7. Persist the Run.
        Run savedRun = runRepository.save(run);

        // 8. Create the queue job in the SAME transaction. (f queue-job persistence fails, the Run insertion also rolls back.This is the transactional consistency we want.)
        QueueJob queueJob = new QueueJob(savedRun.getRunId());

        queueJobRepository.save(queueJob);

        return toResponse(savedRun);
    }

    @Transactional(readOnly = true)
    public RunTraceResponse getRunTrace(String runId) {
        Run run = runRepository.findByRunId(runId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Run not found: " + runId
                ));

        List<StepTraceResponse> steps = stepExecutionRepository
                .findByRunIdOrderByExecutionSequenceAsc(runId)
                .stream()
                .map(this::toStepTrace)
                .toList();

        return new RunTraceResponse(
                run.getRunId(),
                run.getWorkflowId(),
                run.getWorkflowVersion(),
                run.getStatus(),
                run.getTriggerType(),
                run.getCurrentNodeId(),
                run.getStepsExecuted(),
                run.getAiTokensUsed(),
                run.getError(),
                run.getCreatedAt(),
                run.getStartedAt(),
                run.getFinishedAt(),
                steps
        );
    }

    @Transactional(readOnly = true)
    public List<RunResponse> listRuns(String workflowId) {
        List<Run> runs = (workflowId != null && !workflowId.isBlank())
                ? runRepository.findByWorkflowIdOrderByCreatedAtDesc(workflowId)
                : runRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));

        return runs.stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RunResponse cancelRun(String runId) {
        Run run = runRepository.findByRunIdForUpdate(runId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Run not found: " + runId
                ));

        RunStatus status = run.getStatus();
        if (status == RunStatus.SUCCEEDED
                || status == RunStatus.FAILED
                || status == RunStatus.CANCELLED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot cancel run in terminal status: " + status.toJson()
            );
        }

        run.markCancelled();
        queueJobRepository.findByRunId(runId).ifPresent(QueueJob::cancel);

        return toResponse(run);
    }

    private StepTraceResponse toStepTrace(StepExecution step) {
        return new StepTraceResponse(
                step.getExecutionSequence(),
                step.getNodeId(),
                step.getNodeType(),
                step.getStatus(),
                step.getAttempt(),
                step.getInput(),
                step.getOutput(),
                step.getError(),
                step.getIdempotencyKey(),
                step.getTokensPrompt(),
                step.getTokensCompletion(),
                step.getDurationMs(),
                step.getStartedAt(),
                step.getFinishedAt()
        );
    }

    private RunResponse toResponse(Run run) {

        return new RunResponse(
                run.getRunId(),
                run.getWorkflowId(),
                run.getWorkflowVersion(),
                run.getStatus(),
                run.getTriggerType(),
                run.getStepsExecuted(),
                run.getCreatedAt(),
                run.getStartedAt(),
                run.getFinishedAt()
        );
    }
}
