package com.relay.backend.workflow.exception;

import java.util.List;

public class WorkflowValidationException extends RuntimeException {

    private final List<String> errors;

    public WorkflowValidationException(List<String> errors) {
        super("Workflow validation failed");
        this.errors = List.copyOf(errors);
    }

    public List<String> getErrors() {
        return errors;
    }
}
