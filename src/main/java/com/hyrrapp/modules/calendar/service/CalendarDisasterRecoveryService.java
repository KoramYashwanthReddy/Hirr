package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarBackupVerificationResultDto;
import com.hyrrapp.modules.calendar.dto.CalendarDisasterRecoveryPlanDto;
import com.hyrrapp.modules.calendar.dto.CalendarDisasterRecoverySimulationResultDto;

public interface CalendarDisasterRecoveryService {

    CalendarDisasterRecoveryPlanDto getDisasterRecoveryPlan(String currentUserEmail);

    CalendarBackupVerificationResultDto verifyBackupIntegrity(String currentUserEmail);

    CalendarDisasterRecoverySimulationResultDto simulateRecoveryScenario(String scenario, String currentUserEmail);
}
