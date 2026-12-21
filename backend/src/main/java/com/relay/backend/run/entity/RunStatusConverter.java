package com.relay.backend.run.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Locale;

@Converter
public class RunStatusConverter
        implements AttributeConverter<RunStatus, String> {

    @Override
    public String convertToDatabaseColumn(RunStatus status) {
        return status == null
                ? null
                : status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public RunStatus convertToEntityAttribute(String value) {
        return value == null
                ? null
                : RunStatus.valueOf(value.toUpperCase(Locale.ROOT));
    }
}