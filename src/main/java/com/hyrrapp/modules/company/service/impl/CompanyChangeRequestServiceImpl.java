package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.modules.company.dto.CompanyChangeRequestDto;
import com.hyrrapp.modules.company.dto.CompanyChangeRequestResponse;
import com.hyrrapp.modules.company.entity.CompanyChangeRequest;
import com.hyrrapp.modules.company.repository.CompanyChangeRequestRepository;
import com.hyrrapp.modules.company.service.CompanyChangeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompanyChangeRequestServiceImpl implements CompanyChangeRequestService {

    private final CompanyChangeRequestRepository changeRequestRepository;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a");

    @Override
    @Transactional
    public CompanyChangeRequestResponse createChangeRequest(Long companyId, CompanyChangeRequestDto dto, MultipartFile proofFile) {
        long count = changeRequestRepository.countByCompanyId(companyId) + 1;
        String ticketNumber = String.format("RC-2026-%03d", count);

        byte[] fileBytes = null;
        String fileName = null;
        if (proofFile != null && !proofFile.isEmpty()) {
            fileName = proofFile.getOriginalFilename();
            try {
                fileBytes = proofFile.getBytes();
            } catch (IOException e) {
                throw new RuntimeException("Failed to process proof file upload", e);
            }
        }

        CompanyChangeRequest entity = CompanyChangeRequest.builder()
                .companyId(companyId)
                .ticketNumber(ticketNumber)
                .section(dto.getSection() != null ? dto.getSection() : "basic")
                .targetField(dto.getTargetField() != null ? dto.getTargetField() : "Company Name")
                .currentValue(dto.getCurrentValue())
                .requestedValue(dto.getRequestedValue())
                .reason(dto.getReason())
                .proofFileName(fileName)
                .proofFileData(fileBytes)
                .status("PENDING_REVIEW")
                .submittedAt(LocalDateTime.now())
                .build();

        CompanyChangeRequest saved = changeRequestRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyChangeRequestResponse> getCompanyChangeRequests(Long companyId) {
        return changeRequestRepository.findByCompanyIdOrderBySubmittedAtDesc(companyId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyChangeRequestResponse getChangeRequestById(Long requestId) {
        CompanyChangeRequest entity = changeRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Change request not found with ID: " + requestId));
        return mapToResponse(entity);
    }

    private CompanyChangeRequestResponse mapToResponse(CompanyChangeRequest entity) {
        return CompanyChangeRequestResponse.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .ticketNumber(entity.getTicketNumber())
                .section(entity.getSection())
                .targetField(entity.getTargetField())
                .currentValue(entity.getCurrentValue())
                .requestedValue(entity.getRequestedValue())
                .reason(entity.getReason())
                .proofFileName(entity.getProofFileName())
                .hasProofFile(entity.getProofFileData() != null && entity.getProofFileData().length > 0)
                .status(entity.getStatus())
                .submittedAtFormatted(entity.getSubmittedAt() != null ? entity.getSubmittedAt().format(DATE_FORMATTER) : "")
                .adminNotes(entity.getAdminNotes())
                .build();
    }
}
