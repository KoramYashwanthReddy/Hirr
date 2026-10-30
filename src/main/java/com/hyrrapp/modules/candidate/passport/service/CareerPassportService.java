package com.hyrrapp.modules.candidate.passport.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.passport.dto.*;

import java.util.List;

public interface CareerPassportService {

    CareerPassportSummaryDto getCareerPassport(UserPrincipal principal);

    CareerPassportExportDto exportCareerPassport(UserPrincipal principal);

    // Cover Letter Kit Operations
    List<CandidateCoverLetterDto> getCoverLetters(UserPrincipal principal);

    CandidateCoverLetterDto getCoverLetter(UserPrincipal principal, Long id);

    CandidateCoverLetterDto createCoverLetter(UserPrincipal principal, CreateCoverLetterRequest request);

    CandidateCoverLetterDto updateCoverLetter(UserPrincipal principal, Long id, CreateCoverLetterRequest request);

    void deleteCoverLetter(UserPrincipal principal, Long id);

    CandidateCoverLetterDto setDefaultCoverLetter(UserPrincipal principal, Long id);

    // Reusable Application Answers
    List<CandidateReusableAnswerDto> getReusableAnswers(UserPrincipal principal);

    CandidateReusableAnswerDto saveReusableAnswer(UserPrincipal principal, SaveReusableAnswerRequest request);

    void deleteReusableAnswer(UserPrincipal principal, Long id);

    void deleteReusableAnswerByKey(UserPrincipal principal, String questionKey);

    // Application Prefill Kit
    ApplicationPrefillKitDto generateApplicationPrefillKit(UserPrincipal principal, Long jobId);
}

