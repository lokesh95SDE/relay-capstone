package com.relay.backend.run.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Locale;

@Converter
public class TriggerTypeConverter
        implements AttributeConverter<TriggerType, String> {

    @Override
    public String convertToDatabaseColumn(TriggerType type) {
        return type == null
                ? null
                : type.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public TriggerType convertToEntityAttribute(String value) {
        return value == null
                ? null
                : TriggerType.valueOf(value.toUpperCase(Locale.ROOT));
    }
}