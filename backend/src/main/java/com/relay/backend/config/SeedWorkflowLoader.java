
package com.relay.backend.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relay.backend.workflow.entity.Workflow;
import com.relay.backend.workflow.repository.WorkflowRepository;
import com.relay.backend.workflow.service.WorkflowService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class SeedWorkflowLoader implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(SeedWorkflowLoader.class);

    private final ObjectMapper objectMapper;
    private final WorkflowService workflowService;
    private final WorkflowRepository workflowRepository;
    private final String seedPath;

    public SeedWorkflowLoader(
            ObjectMapper objectMapper,
            WorkflowService workflowService,
            WorkflowRepository workflowRepository,
            @Value("${relay.seed.path}") String seedPath
    ) {
        this.objectMapper = objectMapper;
        this.workflowService = workflowService;
        this.workflowRepository = workflowRepository;
        this.seedPath = seedPath;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {

        Path path = Path.of(seedPath)
                .toAbsolutePath()
                .normalize();

        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new IllegalStateException(
                    "Seed workflow file not found: " + path
            );
        }

        log.info("Loading seed workflows from: {}", path);

        JsonNode root = objectMapper.readTree(path.toFile());
        JsonNode workflows = root.path("workflows");

        if (!workflows.isArray()) {
            throw new IllegalStateException(
                    "Invalid seed file: 'workflows' must be an array"
            );
        }

        int created = 0;
        int published = 0;
        int skipped = 0;

        for (JsonNode definition : workflows) {

            String workflowId = definition.path("id").asText(null);

            if (workflowId == null || workflowId.isBlank()) {
                throw new IllegalStateException(
                        "Seed workflow is missing its id"
                );
            }

            if (!workflowRepository.existsById(workflowId)) {

                log.info(
                        "Creating seed workflow: {}",
                        workflowId
                );

                workflowService.createWorkflow(definition);
                created++;

                // Publish the newly created workflow.
                workflowService.publishWorkflow(workflowId);
                published++;

                log.info(
                        "Seed workflow published: {}",
                        workflowId
                );

            } else {

                Workflow existing = workflowRepository.findById(workflowId)
                        .orElseThrow(() -> new IllegalStateException(
                                "Workflow existence check and lookup disagree: "
                                        + workflowId
                        ));

                if ("PUBLISHED".equals(
                        existing.getStatus().name()
                )) {
                    log.info(
                            "Seed workflow already published; skipping: {}",
                            workflowId
                    );
                    skipped++;
                    continue;
                }

                // Recover a previous startup that created the workflow
                // but stopped before publishing it.
                log.info(
                        "Existing seed workflow is not published. "
                                + "Publishing existing draft: {}",
                        workflowId
                );

                workflowService.publishWorkflow(workflowId);
                published++;
            }
        }

        log.info(
                "Seed loading completed. Created: {}, Published: {}, Skipped: {}",
                created,
                published,
                skipped
        );
    }
}
