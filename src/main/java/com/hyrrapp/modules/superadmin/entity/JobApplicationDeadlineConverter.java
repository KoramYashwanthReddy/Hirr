package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Keeps the existing date-string API contract while storing deadlines as an
 * instant in PostgreSQL. Historical date-only values use UTC midnight.
 */
@Converter
public class JobApplicationDeadlineConverter implements AttributeConverter<String, Instant> {

    @Override
    public Instant convertToDatabaseColumn(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return LocalDate.parse(trimmed).atStartOfDay().toInstant(ZoneOffset.UTC);
        } catch (RuntimeException ignored) {
            // A timestamp is allowed for service-written postings.
        }
        try {
            return Instant.parse(trimmed);
        } catch (RuntimeException ignored) {
            // Accept an explicit offset or a legacy local date-time below.
        }
        try {
            return OffsetDateTime.parse(trimmed).toInstant();
        } catch (RuntimeException ignored) {
            return LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC);
        }
    }

    @Override
    public String convertToEntityAttribute(Instant value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC).toLocalDate().toString();
    }
}
