package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.user.dto.JobAlertDto;
import com.hyrrapp.modules.user.dto.JobAlertEvaluationResultDto;

import java.util.List;

public interface JobAlertService {

    List<JobAlertDto> getUserAlerts(Long userId);

    JobAlertDto getAlertById(Long userId, Long alertId);

    JobAlertDto createAlert(Long userId, JobAlertDto request);

    JobAlertDto updateAlert(Long userId, Long alertId, JobAlertDto request);

    void deleteAlert(Long userId, Long alertId);

    JobAlertEvaluationResultDto evaluateAlert(Long alertId, Long requestingUserId);

    int evaluateAllActiveAlerts();
}
