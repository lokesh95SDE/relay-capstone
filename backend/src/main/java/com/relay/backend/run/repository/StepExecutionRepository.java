package com.relay.backend.run.repository;

import com.relay.backend.run.entity.StepExecution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StepExecutionRepository
        extends JpaRepository<StepExecution, Long> {

    Optional<StepExecution> findByRunIdAndExecutionSequence(
            String runId,
            Integer executionSequence
    );

    List<StepExecution> findByRunIdOrderByExecutionSequenceAsc(
            String runId
    );

    Optional<StepExecution> findFirstByRunIdOrderByExecutionSequenceDesc(
            String runId
    );

    boolean existsByRunIdAndStatus(
            String runId,
            com.relay.backend.run.entity.StepExecutionStatus status
    );
}