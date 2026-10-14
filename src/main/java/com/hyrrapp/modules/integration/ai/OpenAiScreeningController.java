package com.hyrrapp.modules.integration.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.ai.dto.AiScreeningRequest;
import com.hyrrapp.modules.integration.dto.IntegrationInstanceDto;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/v1/integrations/instances/{instanceId}/ai")
public class OpenAiScreeningController {
    private final IntegrationInstanceService instanceService;
    private final IntegrationAdapterRegistry adapterRegistry;
    private final IntegrationCredentialVaultService vaultService;
    private final ObjectMapper objectMapper;

    @PostMapping("/screen")
    public ResponseEntity<ApiResponse<AdapterOperationResult>> screen(@AuthenticationPrincipal UserPrincipal principal,
                                                                        @PathVariable Long instanceId,
                                                                        @Valid @RequestBody AiScreeningRequest request) {
        if (principal == null) throw new AccessDeniedException("Authentication required");
        IntegrationInstanceDto instance = instanceService.getInstanceById(principal, instanceId);
        if (!"openai-screening".equals(instance.getProviderId())) throw new IllegalArgumentException("This endpoint is only available for OpenAI screening instances");
        if (!instance.isEnabled() || instance.getStatus() != IntegrationLifecycleState.CONNECTED) throw new IllegalStateException("Connect the OpenAI instance before screening");
        Map<String, Object> configuration = parse(instance.getConfigMetadata());
        Map<String, String> credentials = vaultService.getDecryptedCredentials(principal, instanceId);
        AdapterExecutionContext context = AdapterExecutionContext.builder().instanceId(instanceId).providerId(instance.getProviderId()).instanceName(instance.getName()).scope(instance.getScope()).companyId(instance.getCompanyId()).userId(instance.getUserId()).configuration(configuration).credentials(credentials).correlationId(UUID.randomUUID().toString()).performedBy(principal.getUsername()).build();
        AdapterOperationResult result = adapterRegistry.getRequiredAdapter("openai-screening").executeOperation("AI_SCREENING", context, Map.of("prompt", request.getPrompt().trim()));
        return ResponseEntity.ok(ApiResponse.success("AI screening completed", result));
    }

    private Map<String, Object> parse(String json) { if (json == null || json.isBlank()) return Map.of(); try { return objectMapper.readValue(json, Map.class); } catch (Exception e) { return Map.of(); } }
}
