package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.CompanyVerificationFullResponse;
import com.hyrrapp.modules.company.entity.CompanyDocument;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface CompanyDocumentService {
    CompanyVerificationFullResponse getFullVerificationData(Long companyId);
    List<CompanyVerificationFullResponse.DocumentItemDto> getCompanyDocuments(Long companyId);
    CompanyDocument uploadDocument(Long companyId, String docType, MultipartFile file) throws IOException;
    CompanyDocument getDocumentById(Long companyId, Long documentId);
}
