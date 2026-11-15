package com.hyrrapp.modules.support.queue.controller;

import com.hyrrapp.modules.support.queue.dto.AddQueueMemberRequest;
import com.hyrrapp.modules.support.queue.dto.CreateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.dto.QueueMembershipDto;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.dto.UpdateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/queues")
public class SupportQueueController {

    private final SupportQueueService supportQueueService;

    public SupportQueueController(SupportQueueService supportQueueService) {
        this.supportQueueService = supportQueueService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<SupportQueueDto>> getAllQueues(
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false, defaultValue = "false") Boolean enabledOnly) {
        List<SupportQueueDto> queues = supportQueueService.getAllQueues(companyId, enabledOnly);
        return ResponseEntity.ok(queues);
    }

    @GetMapping("/{queueId}")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportQueueDto> getQueueById(@PathVariable String queueId) {
        return supportQueueService.getQueueById(queueId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportQueueDto> createQueue(
            @Valid @RequestBody CreateSupportQueueRequest request,
            Authentication authentication) {
        Long actorId = resolveActorId(authentication);
        SupportQueueDto created = supportQueueService.createQueue(request, actorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{queueId}")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportQueueDto> updateQueue(
            @PathVariable String queueId,
            @Valid @RequestBody UpdateSupportQueueRequest request,
            Authentication authentication) {
        Long actorId = resolveActorId(authentication);
        SupportQueueDto updated = supportQueueService.updateQueue(queueId, request, actorId);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{queueId}")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> disableQueue(
            @PathVariable String queueId,
            Authentication authentication) {
        Long actorId = resolveActorId(authentication);
        supportQueueService.deleteOrDisableQueue(queueId, actorId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{queueId}/members")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<QueueMembershipDto>> getQueueMembers(@PathVariable String queueId) {
        List<QueueMembershipDto> members = supportQueueService.getQueueMembers(queueId);
        return ResponseEntity.ok(members);
    }

    @PostMapping("/{queueId}/members")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<QueueMembershipDto> addQueueMember(
            @PathVariable String queueId,
            @Valid @RequestBody AddQueueMemberRequest request,
            Authentication authentication) {
        Long actorId = resolveActorId(authentication);
        QueueMembershipDto membership = supportQueueService.addQueueMember(queueId, request, actorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(membership);
    }

    @DeleteMapping("/{queueId}/members/{userId}")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> removeQueueMember(
            @PathVariable String queueId,
            @PathVariable Long userId,
            Authentication authentication) {
        Long actorId = resolveActorId(authentication);
        supportQueueService.removeQueueMember(queueId, userId, actorId);
        return ResponseEntity.noContent().build();
    }

    private Long resolveActorId(Authentication authentication) {
        // Fallback or demo id if principal is string
        return 100L;
    }
}

