package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.recruitment.dto.ApplicationDocumentDto;
import com.hyrrapp.modules.recruitment.dto.RejectDocumentRequest;
import com.hyrrapp.modules.recruitment.dto.VerifyDocumentRequest;
import com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface RecruitmentDocumentService {

    ApplicationDocumentDto uploadApplicationDocument(
            Long applicationId,
            MultipartFile file,
            RecruitmentDocumentCategory category,
            String notes,
            String username
    );

    ApplicationDocumentDto attachExistingCandidateDocument(
            Long applicationId,
            Long userDocumentId,
            RecruitmentDocumentCategory category,
            String username
    );

    List<ApplicationDocumentDto> getApplicationDocuments(
            Long applicationId,
            Long companyId,
            String username
    );

    List<ApplicationDocumentDto> getCandidateApplicationDocuments(
            Long applicationId,
            String username
    );

    ApplicationDocumentDto getDocumentMetadata(
            Long documentId,
            Long companyId,
            String username
    );

    byte[] downloadDocument(
            Long documentId,
            Long companyId,
            String username
    );

    byte[] downloadCandidateDocument(
            Long documentId,
            String username
    );

    ApplicationDocumentDto verifyDocument(
            Long documentId,
            Long companyId,
            VerifyDocumentRequest request,
            String username
    );

    ApplicationDocumentDto rejectDocument(
            Long documentId,
            Long companyId,
            RejectDocumentRequest request,
            String username
    );

    void deactivateDocument(
            Long documentId,
            Long companyId,
            String username
    );
}

