package com.hyrrapp.modules.candidate.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.dto.ResumeIngestionConfigDto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CandidateResumeService {

    ResumeIngestionConfigDto getIngestionConfig();

    CandidateResumeDto uploadResume(UserPrincipal principal, MultipartFile file, String description, Boolean isPrimary);

    CandidateResumeDto uploadResumeVersion(UserPrincipal principal, Long parentResumeId, MultipartFile file, String description);

    List<CandidateResumeDto> listResumes(UserPrincipal principal);

    CandidateResumeDto getResume(UserPrincipal principal, Long resumeId);

    List<CandidateResumeDto> getResumeVersions(UserPrincipal principal, Long resumeId);

    void setDefaultResume(UserPrincipal principal, Long resumeId);

    void deactivateOrDeleteResume(UserPrincipal principal, Long resumeId);

    byte[] downloadResume(UserPrincipal principal, Long resumeId);

    CandidateResumeDto getResumeMetadata(UserPrincipal principal, Long resumeId);

    byte[] downloadApplicationResume(UserPrincipal recruiterPrincipal, Long applicationId, Long resumeId);

    byte[] previewResume(UserPrincipal principal, Long resumeId);

    byte[] previewApplicationResume(UserPrincipal recruiterPrincipal, Long applicationId, Long resumeId);

    CandidateResumeDto updateResumeMetadata(UserPrincipal principal, Long resumeId, String originalFilename, String description);

    String generateShareToken(UserPrincipal principal, Long resumeId, int durationMinutes);

    byte[] getSharedResumeContent(String token);

    void revokeShareToken(UserPrincipal principal, Long resumeId, String token);
}
