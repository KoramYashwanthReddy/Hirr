package com.hyrrapp.modules.support.monitoring.service;

import com.hyrrapp.modules.support.monitoring.dto.RecoveryRequestDto;
import com.hyrrapp.modules.support.monitoring.dto.RecoveryResultDto;

public interface DelegatedRecoveryService {
    RecoveryResultDto executeRecovery(RecoveryRequestDto request, String performedBy);
}

