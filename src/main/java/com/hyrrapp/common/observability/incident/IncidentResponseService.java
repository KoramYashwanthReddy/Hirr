package com.hyrrapp.common.observability.incident;

import com.hyrrapp.common.observability.alert.AlertSeverity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class IncidentResponseService {

    private final Map<String, IncidentRecord> incidents = new ConcurrentHashMap<>();

    public IncidentRecord declareIncident(String title, AlertSeverity severity, String commanderRole, List<String> affectedServices) {
        String incidentId = "INC-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        IncidentRecord incident = IncidentRecord.builder()
                .incidentId(incidentId)
                .title(title)
                .severity(severity)
                .state(IncidentState.DETECTED)
                .declaredAt(Instant.now())
                .incidentCommanderRole(commanderRole != null ? commanderRole : "INCIDENT_COMMANDER")
                .affectedServices(affectedServices != null ? new ArrayList<>(affectedServices) : new ArrayList<>())
                .build();

        incident.getTimeline().add(IncidentRecord.TimelineEntry.builder()
                .timestamp(Instant.now())
                .actorRole(incident.getIncidentCommanderRole())
                .action("Incident declared: " + title + " (" + severity + ")")
                .build());

        incidents.put(incidentId, incident);
        log.warn("[INCIDENT-DECLARED] {} [{}] - Commander: {}", incidentId, title, incident.getIncidentCommanderRole());
        return incident;
    }

    public IncidentRecord updateState(String incidentId, IncidentState newState, String notes, String actorRole) {
        IncidentRecord incident = incidents.get(incidentId);
        if (incident == null) {
            throw new IllegalArgumentException("Incident not found: " + incidentId);
        }

        incident.setState(newState);
        incident.getTimeline().add(IncidentRecord.TimelineEntry.builder()
                .timestamp(Instant.now())
                .actorRole(actorRole != null ? actorRole : "OPERATOR")
                .action("State updated to " + newState + (notes != null ? ": " + notes : ""))
                .build());

        if (newState == IncidentState.RESOLVED && incident.getResolvedAt() == null) {
            incident.setResolvedAt(Instant.now());
        }

        log.info("[INCIDENT-STATE-CHANGE] {} -> {} by {}", incidentId, newState, actorRole);
        return incident;
    }

    public void addTimelineEvent(String incidentId, String actorRole, String action) {
        IncidentRecord incident = incidents.get(incidentId);
        if (incident != null) {
            incident.getTimeline().add(IncidentRecord.TimelineEntry.builder()
                    .timestamp(Instant.now())
                    .actorRole(actorRole)
                    .action(action)
                    .build());
        }
    }

    public IncidentRecord resolveIncident(String incidentId, String rootCause, String actorRole) {
        IncidentRecord incident = updateState(incidentId, IncidentState.RESOLVED, "Root cause: " + rootCause, actorRole);
        incident.setRootCause(rootCause);
        return incident;
    }

    public IncidentRecord recordBlamelessReview(String incidentId, String rootCause, List<String> correctiveActions) {
        IncidentRecord incident = updateState(incidentId, IncidentState.REVIEWED, "Blameless post-incident review recorded", "SRE_LEAD");
        if (rootCause != null) {
            incident.setRootCause(rootCause);
        }
        if (correctiveActions != null) {
            incident.getCorrectiveActions().addAll(correctiveActions);
        }
        return incident;
    }

    public Optional<IncidentRecord> getIncident(String incidentId) {
        return Optional.ofNullable(incidents.get(incidentId));
    }

    public List<IncidentRecord> getActiveIncidents() {
        return incidents.values().stream()
                .filter(i -> i.getState() != IncidentState.RESOLVED && i.getState() != IncidentState.REVIEWED)
                .toList();
    }
}
