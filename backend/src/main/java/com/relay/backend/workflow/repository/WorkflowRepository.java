package com.relay.backend.workflow.repository;

import com.relay.backend.workflow.entity.Workflow;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WorkflowRepository
        extends JpaRepository<Workflow, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Workflow w WHERE w.id = :workflowId")
    Optional<Workflow> findByIdForUpdate(
            @Param("workflowId") String workflowId
    );
}
