package com.hyrrapp.common.incident.dto;

import java.time.Instant;
import java.util.List;

public final class Phase01SecurityGateDtos {
    private Phase01SecurityGateDtos() { }

    public record Finding(String findingCode, String title, String severity, String status,
                          String evidenceStatus, String ownerModule, String evidence) { }
    public record Gate(String gateId, String decision, String reason, List<Finding> findings,
                       List<String> mandatoryControls, Instant evaluatedAt) { }
}
