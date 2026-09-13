package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.CompanyChangeRequestDto;
import com.hyrrapp.modules.company.dto.CompanyChangeRequestResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CompanyChangeRequestService {
    CompanyChangeRequestResponse createChangeRequest(Long companyId, CompanyChangeRequestDto dto, MultipartFile proofFile);
    List<CompanyChangeRequestResponse> getCompanyChangeRequests(Long companyId);
    CompanyChangeRequestResponse getChangeRequestById(Long requestId);
}
