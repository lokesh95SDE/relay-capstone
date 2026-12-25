package com.relay.backend.run.repository;

import com.relay.backend.run.entity.Run;
import com.relay.backend.run.entity.RunStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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
//ensures the Run status update is protected against concurrent modifications.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Run r WHERE r.runId = :runId")
    Optional<Run> findByRunIdForUpdate(
            @Param("runId") String runId
    );


}