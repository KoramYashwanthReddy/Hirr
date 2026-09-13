package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/interviews")
@RequiredArgsConstructor
public class CalendarInterviewController {

    private final CalendarIntegrationService calendarIntegrationService;

    @PostMapping("/{id}/calendar/sync")
    public ResponseEntity<ApiResponse<CalendarSyncResponse>> syncInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarSyncResponse response = calendarIntegrationService.syncInterview(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview synchronized with external calendar", response));
    }

    @GetMapping("/{id}/calendar")
    public ResponseEntity<ApiResponse<CalendarSyncResponse>> getInterviewSyncStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarSyncResponse response = calendarIntegrationService.getInterviewSyncStatus(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interview calendar synchronization status retrieved", response));
    }

    @GetMapping("/{id}/calendar.ics")
    public ResponseEntity<Resource> downloadIcs(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        String icsContent = calendarIntegrationService.generateIcs(id, userDetails.getUsername());
        byte[] bytes = icsContent.getBytes(StandardCharsets.UTF_8);
        ByteArrayResource resource = new ByteArrayResource(bytes);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"interview-" + id + ".ics\"")
                .contentType(MediaType.parseMediaType("text/calendar; charset=utf-8"))
                .contentLength(bytes.length)
                .body(resource);
    }
}
