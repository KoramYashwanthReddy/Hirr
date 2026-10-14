package com.hyrrapp.modules.integration.alerts.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.dto.AlertEvaluationResultDto;

public interface IntegrationAlertEvaluationService {

    AlertEvaluationResultDto evaluateAll();

    AlertEvaluationResultDto evaluateForUser(UserPrincipal principal);
}
