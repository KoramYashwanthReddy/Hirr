package com.hyrrapp.modules.support.knowledge.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.ContextMappingDto;
import com.hyrrapp.modules.support.knowledge.dto.CreateContextMappingRequest;
import com.hyrrapp.modules.support.knowledge.dto.UpdateContextMappingRequest;
import com.hyrrapp.modules.support.knowledge.service.ContextualKnowledgeDiscoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/admin/knowledge/context-mappings")
@RequiredArgsConstructor
public class ContextMappingAdminController {

    private final ContextualKnowledgeDiscoveryService discoveryService;

    @GetMapping
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<List<ContextMappingDto>> listMappings(
            @RequestParam(required = false) String contextId,
            @RequestParam(required = false) Boolean activeOnly) {
        return ResponseEntity.ok(discoveryService.listContextMappings(contextId, activeOnly));
    }

    @GetMapping("/contexts")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<Set<String>> listSupportedContexts() {
        return ResponseEntity.ok(discoveryService.getSupportedContexts());
    }

    @GetMapping("/{mappingId}")
    @PreAuthorize("@supportSecurity.canReadKnowledgeArticles()")
    public ResponseEntity<ContextMappingDto> getMappingDetail(@PathVariable String mappingId) {
        return discoveryService.getContextMappingById(mappingId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageContextMappings()")
    public ResponseEntity<ContextMappingDto> createMapping(
            @Valid @RequestBody CreateContextMappingRequest request,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        ContextMappingDto created = discoveryService.createContextMapping(request, actorName);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{mappingId}")
    @PreAuthorize("@supportSecurity.canManageContextMappings()")
    public ResponseEntity<ContextMappingDto> updateMapping(
            @PathVariable String mappingId,
            @Valid @RequestBody UpdateContextMappingRequest request,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        return ResponseEntity.ok(discoveryService.updateContextMapping(mappingId, request, actorName));
    }

    @PatchMapping("/{mappingId}/status")
    @PreAuthorize("@supportSecurity.canManageContextMappings()")
    public ResponseEntity<ContextMappingDto> updateMappingStatus(
            @PathVariable String mappingId,
            @RequestBody Map<String, Boolean> payload,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        boolean active = payload != null && Boolean.TRUE.equals(payload.get("active"));
        return ResponseEntity.ok(discoveryService.updateContextMappingStatus(mappingId, active, actorName));
    }

    @DeleteMapping("/{mappingId}")
    @PreAuthorize("@supportSecurity.canManageContextMappings()")
    public ResponseEntity<Map<String, String>> deleteMapping(
            @PathVariable String mappingId,
            Authentication authentication) {
        String actorName = resolveActorName(authentication);
        discoveryService.deleteContextMapping(mappingId, actorName);
        return ResponseEntity.ok(Map.of(
                "message", "Context mapping '" + mappingId + "' deleted successfully",
                "mappingId", mappingId
        ));
    }

    private String resolveActorName(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up) {
            return up.getEmail() != null ? up.getEmail() : up.getUsername();
        }
        return "admin@hyrrapp.com";
    }
}
