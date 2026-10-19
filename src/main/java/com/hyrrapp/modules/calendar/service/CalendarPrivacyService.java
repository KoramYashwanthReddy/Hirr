package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarAnonymizeCandidateRequest;
import com.hyrrapp.modules.calendar.dto.CalendarAnonymizeResultDto;
import com.hyrrapp.modules.calendar.dto.CalendarPrivacySarExportDto;

public interface CalendarPrivacyService {

    CalendarPrivacySarExportDto exportSubjectDossier(String subjectEmail, Long companyId, String currentUserEmail);

    CalendarAnonymizeResultDto anonymizeCandidateData(CalendarAnonymizeCandidateRequest request, String currentUserEmail);
}
