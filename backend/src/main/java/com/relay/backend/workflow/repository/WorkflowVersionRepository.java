
package com.relay.backend.workflow.repository;

import com.relay.backend.workflow.entity.WorkflowStatus;
import com.relay.backend.workflow.entity.WorkflowVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowVersionRepository
        extends JpaRepository<WorkflowVersion, Long> {

    Optional<WorkflowVersion> findByWorkflow_IdAndVersionNumber(
            String workflowId,
            Integer versionNumber
    );

    Optional<WorkflowVersion>
    findFirstByWorkflow_IdAndStatusOrderByVersionNumberDesc(
            String workflowId,
            WorkflowStatus status
    );

    List<WorkflowVersion> findByWorkflow_IdOrderByVersionNumberAsc(
            String workflowId
    );
}
