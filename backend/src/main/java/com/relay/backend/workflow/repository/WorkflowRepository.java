package com.relay.backend.workflow.repository;

import com.relay.backend.workflow.entity.Workflow;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowRepository
        extends JpaRepository<Workflow, String> {
}