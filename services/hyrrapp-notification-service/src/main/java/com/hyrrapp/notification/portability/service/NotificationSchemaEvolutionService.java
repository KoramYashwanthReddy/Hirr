package com.hyrrapp.notification.portability.service;

import com.hyrrapp.notification.portability.dto.NotificationMigrationCheckpointDto;
import com.hyrrapp.notification.portability.dto.SchemaIntegrityReportDto;

import java.util.List;

public interface NotificationSchemaEvolutionService {

    SchemaIntegrityReportDto verifyDatabaseIntegrity();

    List<NotificationMigrationCheckpointDto> getMigrationCheckpoints();

    NotificationMigrationCheckpointDto recordMigrationCheckpoint(String version, String description, long executionTimeMs, boolean integrityPassed, String appliedBy);
}

