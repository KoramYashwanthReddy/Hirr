package com.hyrrapp.modules.support.ai.service;

import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;

public interface AiSupportService {
    ExecuteAiOperationResponse executeOperation(ExecuteAiOperationRequest request, String requesterUserId, String requesterRole);
}

