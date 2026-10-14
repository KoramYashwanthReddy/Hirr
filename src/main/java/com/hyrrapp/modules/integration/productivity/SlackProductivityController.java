package com.hyrrapp.modules.integration.productivity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.dto.IntegrationInstanceDto;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/v1/integrations/instances/{instanceId}/productivity/slack")
public class SlackProductivityController {
    private final IntegrationInstanceService instanceService;
    private final IntegrationAdapterRegistry adapterRegistry;
    private final IntegrationCredentialVaultService vaultService;
    private final ObjectMapper objectMapper;

    @GetMapping("/workspace")
    public ResponseEntity<ApiResponse<AdapterOperationResult>> workspace(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long instanceId) {
        return ResponseEntity.ok(ApiResponse.success("Slack workspace retrieved", execute(principal, instanceId, "READ_WORKSPACE", Map.of())));
    }

    @GetMapping("/channels")
    public ResponseEntity<ApiResponse<AdapterOperationResult>> channels(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long instanceId,
                                                                          @RequestParam(required = false) String cursor) {
        Map<String, Object> parameters = cursor == null || cursor.isBlank() ? Map.of() : Map.of("cursor", cursor.trim());
        return ResponseEntity.ok(ApiResponse.success("Slack channels retrieved", execute(principal, instanceId, "READ_CHANNELS", parameters)));
    }

    private AdapterOperationResult execute(UserPrincipal principal, Long instanceId, String operation, Map<String, Object> parameters) {
        if (principal == null) throw new AccessDeniedException("Authentication required");
        IntegrationInstanceDto instance = instanceService.getInstanceById(principal, instanceId);
        if (!"slack".equals(instance.getProviderId())) throw new IllegalArgumentException("This endpoint is only available for Slack instances");
        if (!instance.isEnabled() || instance.getStatus() != IntegrationLifecycleState.CONNECTED) throw new IllegalStateException("Connect the Slack instance before reading workspace data");
        Map<String, Object> configuration = parse(instance.getConfigMetadata());
        Map<String, String> credentials = vaultService.getDecryptedCredentials(principal, instanceId);
        AdapterExecutionContext context = AdapterExecutionContext.builder().instanceId(instanceId).providerId("slack").instanceName(instance.getName()).scope(instance.getScope()).companyId(instance.getCompanyId()).userId(instance.getUserId()).configuration(configuration).credentials(credentials).correlationId(UUID.randomUUID().toString()).performedBy(principal.getUsername()).build();
        return adapterRegistry.getRequiredAdapter("slack").executeOperation(operation, context, parameters);
    }

    private Map<String, Object> parse(String json) { if (json == null || json.isBlank()) return Map.of(); try { return objectMapper.readValue(json, Map.class); } catch (Exception e) { return Map.of(); } }
}
