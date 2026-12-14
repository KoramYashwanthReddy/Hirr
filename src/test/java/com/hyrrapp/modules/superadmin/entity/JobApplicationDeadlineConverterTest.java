package com.hyrrapp.modules.superadmin.entity;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class JobApplicationDeadlineConverterTest {

    private final JobApplicationDeadlineConverter converter = new JobApplicationDeadlineConverter();

    @Test
    void storesLegacyDateAtUtcMidnight() {
        assertThat(converter.convertToDatabaseColumn("2027-01-02"))
                .isEqualTo(Instant.parse("2027-01-02T00:00:00Z"));
    }

    @Test
    void acceptsTimestampWithExplicitOffset() {
        assertThat(converter.convertToDatabaseColumn("2027-01-02T05:30:00+05:30"))
                .isEqualTo(Instant.parse("2027-01-02T00:00:00Z"));
    }

    @Test
    void presentsStoredInstantThroughExistingDateApi() {
        assertThat(converter.convertToEntityAttribute(Instant.parse("2027-01-02T12:30:00Z")))
                .isEqualTo("2027-01-02");
    }
}
