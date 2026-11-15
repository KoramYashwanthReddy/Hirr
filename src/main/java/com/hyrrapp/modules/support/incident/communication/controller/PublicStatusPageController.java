package com.hyrrapp.modules.support.incident.communication.controller;

import com.hyrrapp.modules.support.incident.communication.dto.PublicIncidentAdvisoryResponse;
import com.hyrrapp.modules.support.incident.communication.dto.PublicServiceStatusOverviewResponse;
import com.hyrrapp.modules.support.incident.communication.service.PublicStatusPageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PublicStatusPageController {

    private final PublicStatusPageService publicStatusPageService;

    @GetMapping({"/api/v1/public/status", "/api/v1/support/incident-communications/public-status"})
    public ResponseEntity<PublicServiceStatusOverviewResponse> getPublicStatusOverview() {
        return ResponseEntity.ok(publicStatusPageService.getPublicStatusOverview());
    }

    @GetMapping({"/api/v1/public/status/advisories/{reference}", "/api/v1/support/incident-communications/public-status/advisories/{reference}"})
    public ResponseEntity<PublicIncidentAdvisoryResponse> getPublicIncidentAdvisory(@PathVariable String reference) {
        return ResponseEntity.ok(publicStatusPageService.getPublicIncidentAdvisory(reference));
    }
}

