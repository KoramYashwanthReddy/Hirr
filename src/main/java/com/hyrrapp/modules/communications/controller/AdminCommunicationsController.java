package com.hyrrapp.modules.communications.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.communications.dto.CommunicationsStatsResponse;
import com.hyrrapp.modules.communications.dto.SendAnnouncementRequest;
import com.hyrrapp.modules.communications.dto.SendMessageRequest;
import com.hyrrapp.modules.communications.dto.UpdateNotificationSettingsRequest;
import com.hyrrapp.modules.communications.entity.CommunicationMessage;
import com.hyrrapp.modules.communications.entity.NotificationSettings;
import com.hyrrapp.modules.communications.entity.SystemAnnouncement;
import com.hyrrapp.modules.communications.service.AdminCommunicationsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/admin/communications", "/api/app/admin/communications"})
@RequiredArgsConstructor
public class AdminCommunicationsController {

    private final AdminCommunicationsService communicationsService;

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<CommunicationsStatsResponse>> getStats() {
        CommunicationsStatsResponse stats = communicationsService.getCommunicationsStats();
        return ResponseEntity.ok(ApiResponse.success("Communications stats retrieved successfully", stats));
    }

    @GetMapping("/messages")
    public ResponseEntity<ApiResponse<List<CommunicationMessage>>> getMessages(
            @RequestParam(defaultValue = "all") String filter,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(required = false) String query) {
        List<CommunicationMessage> messages = communicationsService.getMessages(filter, status, query);
        return ResponseEntity.ok(ApiResponse.success("Communications messages retrieved successfully", messages));
    }

    @GetMapping("/messages/{id}")
    public ResponseEntity<ApiResponse<CommunicationMessage>> getMessageDetail(@PathVariable Long id) {
        CommunicationMessage message = communicationsService.getMessageDetail(id);
        return ResponseEntity.ok(ApiResponse.success("Communication message detail retrieved successfully", message));
    }

    @PostMapping("/messages")
    public ResponseEntity<ApiResponse<CommunicationMessage>> sendMessage(@RequestBody SendMessageRequest request) {
        CommunicationMessage message = communicationsService.sendMessage(request);
        return ResponseEntity.ok(ApiResponse.success("Message sent successfully", message));
    }

    @PostMapping("/announcement")
    public ResponseEntity<ApiResponse<SystemAnnouncement>> sendAnnouncement(@RequestBody SendAnnouncementRequest request) {
        SystemAnnouncement announcement = communicationsService.sendAnnouncement(request);
        return ResponseEntity.ok(ApiResponse.success("System announcement published successfully", announcement));
    }

    @PatchMapping("/messages/{id}/read")
    public ResponseEntity<ApiResponse<CommunicationMessage>> toggleReadStatus(
            @PathVariable Long id,
            @RequestParam(required = false) Boolean unread) {
        CommunicationMessage message = communicationsService.toggleReadStatus(id, unread);
        return ResponseEntity.ok(ApiResponse.success("Message status updated successfully", message));
    }

    @DeleteMapping("/messages/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteMessage(@PathVariable Long id) {
        communicationsService.deleteMessage(id);
        return ResponseEntity.ok(ApiResponse.success("Message deleted successfully", null));
    }

    @PostMapping("/messages/bulk-read")
    public ResponseEntity<ApiResponse<Void>> bulkReadMessages(@RequestBody List<Long> ids) {
        communicationsService.bulkReadMessages(ids);
        return ResponseEntity.ok(ApiResponse.success("Selected messages marked as read", null));
    }

    @PostMapping("/messages/bulk-delete")
    public ResponseEntity<ApiResponse<Void>> bulkDeleteMessages(@RequestBody List<Long> ids) {
        communicationsService.bulkDeleteMessages(ids);
        return ResponseEntity.ok(ApiResponse.success("Selected messages deleted successfully", null));
    }

    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<NotificationSettings>> getSettings() {
        NotificationSettings settings = communicationsService.getSettings();
        return ResponseEntity.ok(ApiResponse.success("Notification settings retrieved successfully", settings));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<NotificationSettings>> updateSettings(@RequestBody UpdateNotificationSettingsRequest request) {
        NotificationSettings settings = communicationsService.updateSettings(request);
        return ResponseEntity.ok(ApiResponse.success("Notification settings updated successfully", settings));
    }
}
