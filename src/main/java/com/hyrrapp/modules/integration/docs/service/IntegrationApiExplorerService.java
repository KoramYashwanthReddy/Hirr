package com.hyrrapp.modules.integration.docs.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.docs.dto.ExplorerExecutionRequest;
import com.hyrrapp.modules.integration.docs.dto.ExplorerExecutionResponse;

public interface IntegrationApiExplorerService {
    ExplorerExecutionResponse executeRequest(UserPrincipal principal, ExplorerExecutionRequest request, String callerAuthHeader);
}
