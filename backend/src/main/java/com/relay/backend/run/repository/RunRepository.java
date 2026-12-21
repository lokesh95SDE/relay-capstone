package com.relay.backend.run.repository;

import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RunRepository extends JpaRepository<Run, String> {

    Optional<Run> findByRunId(String runId);

    List<Run> findByWorkflowIdOrderByCreatedAtDesc(
            String workflowId
    );

    List<Run> findByStatusOrderByCreatedAtAsc(
            RunStatus status
    );
}