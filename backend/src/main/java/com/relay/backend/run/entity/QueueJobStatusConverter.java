package com.relay.backend.run.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Locale;

@Converter
public class QueueJobStatusConverter
        implements AttributeConverter<QueueJobStatus, String> {

    @Override
    public String convertToDatabaseColumn(QueueJobStatus status) {
        return status == null
                ? null
                : status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public QueueJobStatus convertToEntityAttribute(String value) {
        return value == null
                ? null
                : QueueJobStatus.valueOf(
                value.toUpperCase(Locale.ROOT)
        );
    }
}