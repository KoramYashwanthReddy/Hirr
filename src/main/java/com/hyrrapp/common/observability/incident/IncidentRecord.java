package com.hyrrapp.common.observability.incident;

import com.hyrrapp.common.observability.alert.AlertSeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentRecord {
    private String incidentId;
    private String title;
    private AlertSeverity severity;
    @Builder.Default
    private IncidentState state = IncidentState.DETECTED;
    private Instant declaredAt;
    private Instant resolvedAt;
    private String incidentCommanderRole;
    @Builder.Default
    private List<String> affectedServices = new ArrayList<>();
    private String rootCause;
    @Builder.Default
    private List<TimelineEntry> timeline = new ArrayList<>();
    @Builder.Default
    private List<String> correctiveActions = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TimelineEntry {
        private Instant timestamp;
        private String actorRole;
        private String action;
    }
}
