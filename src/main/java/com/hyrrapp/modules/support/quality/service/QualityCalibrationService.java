package com.hyrrapp.modules.support.quality.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.CreateCalibrationSessionRequest;
import com.hyrrapp.modules.support.quality.dto.QualityCalibrationSessionDto;
import com.hyrrapp.modules.support.quality.dto.RecordCalibrationComparisonRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface QualityCalibrationService {

    Page<QualityCalibrationSessionDto> listCalibrationSessions(Pageable pageable);

    QualityCalibrationSessionDto getCalibrationSession(String sessionId);

    QualityCalibrationSessionDto createCalibrationSession(CreateCalibrationSessionRequest request, UserPrincipal principal);

    QualityCalibrationSessionDto recordComparisons(String sessionId, RecordCalibrationComparisonRequest request, UserPrincipal principal);

    QualityCalibrationSessionDto completeCalibrationSession(String sessionId, UserPrincipal principal);
}

