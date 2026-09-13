package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.OwnershipTransferResponse;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyOwnershipTransfer;
import com.hyrrapp.modules.company.entity.OwnershipTransferStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOwnershipTransferRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyOwnershipTransferService {

    private final CompanyOwnershipTransferRepository transferRepository;
    private final CompanyMemberRepository memberRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final EmailCommunicationService emailService;
    private final SuperAdminAuditLogService auditLogService;

    @Transactional
    public OwnershipTransferResponse initiateTransfer(Long companyId, Long proposedOwnerUserId, User currentOwner) {
        CompanyMember currentOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, currentOwner.getId())
                .orElseThrow(() -> new UnauthorizedException("Access denied: You are not a member of this company"));

        if (currentOwnerMember.getRole() != CompanyRole.COMPANY_OWNER) {
            throw new UnauthorizedException("Only the current COMPANY_OWNER can initiate ownership transfer");
        }

        if (currentOwner.getId().equals(proposedOwnerUserId)) {
            throw new BadRequestException("You are already the owner of this company");
        }

        CompanyMember proposedOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, proposedOwnerUserId)
                .orElseThrow(() -> new BadRequestException("Proposed owner must be an active member of this organization"));

        User proposedUser = proposedOwnerMember.getUser();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        // Cancel any pending transfer
        transferRepository.findByCompanyIdAndCurrentOwnerIdAndStatus(companyId, currentOwner.getId(), OwnershipTransferStatus.PENDING)
                .ifPresent(existing -> {
                    existing.setStatus(OwnershipTransferStatus.CANCELLED);
                    transferRepository.save(existing);
                });

        String token = UUID.randomUUID().toString();
        CompanyOwnershipTransfer transfer = CompanyOwnershipTransfer.builder()
                .company(company)
                .currentOwner(currentOwner)
                .proposedOwner(proposedUser)
                .token(token)
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        CompanyOwnershipTransfer saved = transferRepository.save(transfer);

        auditLogService.logAction(currentOwner.getId(), currentOwner.getEmail(), companyId, company.getEmail(), "OWNERSHIP_TRANSFER_STARTED", "Initiated ownership transfer to " + proposedUser.getEmail());

        // Send email to proposed owner
        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("companyName", company.getName());
            vars.put("currentOwnerName", currentOwner.getName());
            vars.put("transferToken", token);

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(proposedUser.getEmail())
                    .recipientName(proposedUser.getName())
                    .subject("Action Required: Transfer of Company Ownership for " + company.getName())
                    .emailType(EmailType.WELCOME)
                    .templateVariables(vars)
                    .build();
            emailService.sendEmail(emailReq);
        } catch (Exception e) {
            log.warn("Failed to send ownership transfer email to {}: {}", proposedUser.getEmail(), e.getMessage());
        }

        return mapToResponse(saved);
    }

    @Transactional
    public OwnershipTransferResponse acceptTransfer(String token, User acceptingUser) {
        CompanyOwnershipTransfer transfer = transferRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent ownership transfer token"));

        if (transfer.getStatus() != OwnershipTransferStatus.PENDING) {
            throw new BadRequestException("Ownership transfer is no longer active (Status: " + transfer.getStatus() + ")");
        }

        if (transfer.isExpired()) {
            transfer.setStatus(OwnershipTransferStatus.EXPIRED);
            transferRepository.save(transfer);
            throw new BadRequestException("Ownership transfer link has expired.");
        }

        if (!transfer.getProposedOwner().getId().equals(acceptingUser.getId())) {
            throw new UnauthorizedException("Only the designated proposed owner can accept this ownership transfer");
        }

        Long companyId = transfer.getCompany().getId();
        User oldOwner = transfer.getCurrentOwner();
        User newOwner = acceptingUser;

        // 1. Update old owner membership role to COMPANY_ADMIN
        CompanyMember oldOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, oldOwner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Original owner membership not found"));
        oldOwnerMember.setRole(CompanyRole.COMPANY_ADMIN);
        memberRepository.save(oldOwnerMember);

        // 2. Update new owner membership role to COMPANY_OWNER
        CompanyMember newOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, newOwner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Proposed owner membership not found"));
        newOwnerMember.setRole(CompanyRole.COMPANY_OWNER);
        memberRepository.save(newOwnerMember);

        // 3. Update user role if applicable
        newOwner.setRole(Role.COMPANY_OWNER);
        userRepository.save(newOwner);

        // 4. Update contact person on company entity
        Company company = transfer.getCompany();
        company.setContactPersonName(newOwner.getName());
        company.setContactEmail(newOwner.getEmail());
        companyRepository.save(company);

        transfer.setStatus(OwnershipTransferStatus.ACCEPTED);
        CompanyOwnershipTransfer saved = transferRepository.save(transfer);

        auditLogService.logAction(newOwner.getId(), newOwner.getEmail(), companyId, company.getEmail(), "OWNERSHIP_TRANSFER_COMPLETED", "Company ownership transferred from " + oldOwner.getEmail() + " to " + newOwner.getEmail());

        log.info("Company {} ownership successfully transferred from {} to {}", company.getName(), oldOwner.getEmail(), newOwner.getEmail());
        return mapToResponse(saved);
    }

    private OwnershipTransferResponse mapToResponse(CompanyOwnershipTransfer transfer) {
        return OwnershipTransferResponse.builder()
                .id(transfer.getId())
                .companyId(transfer.getCompany().getId())
                .companyName(transfer.getCompany().getName())
                .currentOwnerName(transfer.getCurrentOwner().getName())
                .currentOwnerEmail(transfer.getCurrentOwner().getEmail())
                .proposedOwnerName(transfer.getProposedOwner().getName())
                .proposedOwnerEmail(transfer.getProposedOwner().getEmail())
                .token(transfer.getToken())
                .status(transfer.getStatus())
                .expiresAt(transfer.getExpiresAt())
                .createdAt(transfer.getCreatedAt())
                .build();
    }
}
