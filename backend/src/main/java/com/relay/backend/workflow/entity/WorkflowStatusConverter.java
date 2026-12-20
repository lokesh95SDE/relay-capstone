package com.relay.backend.workflow.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Locale;

/**
 * Keeps the Java enum idiomatic while storing the canonical lowercase status
 * values required by the PostgreSQL check constraint.
 */
@Converter
public class WorkflowStatusConverter
        implements AttributeConverter<WorkflowStatus, String> {

    @Override
    public String convertToDatabaseColumn(WorkflowStatus status) {
        return status == null ? null : status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public WorkflowStatus convertToEntityAttribute(String value) {
        return value == null ? null : WorkflowStatus.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
