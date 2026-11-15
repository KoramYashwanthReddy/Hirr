package com.hyrrapp.modules.support.experience.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.*;

import java.util.List;

public interface SurveyManagementService {
    List<SurveyDto> listSurveys();
    SurveyDto getSurvey(String surveyId);
    SurveyDto createSurvey(CreateSurveyRequest request, UserPrincipal principal);
    SurveyDto updateSurvey(String surveyId, UpdateSurveyRequest request, UserPrincipal principal);
    SurveyDto publishSurvey(String surveyId, UserPrincipal principal);
    SurveyDto retireSurvey(String surveyId, UserPrincipal principal);
    List<SurveyVersionDto> getSurveyVersions(String surveyId);
    SurveyVersionDto getSurveyVersion(String surveyId, Integer versionNumber);
}

