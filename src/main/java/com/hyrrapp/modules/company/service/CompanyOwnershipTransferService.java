package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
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
    private final EmailCommunicationService emailService;
    private final SuperAdminAuditLogService auditLogService;

    @Transactional
    public OwnershipTransferResponse initiateTransfer(Long companyId, Long proposedOwnerUserId, User currentOwner) {
        if (currentOwner == null || !currentOwner.isEnabled()) {
            throw new UnauthorizedException("Only an active account can transfer company ownership");
        }
        Company company = companyRepository.findByIdForUpdate(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new BadRequestException("Ownership cannot be transferred for an inactive company");
        }
        CompanyMember currentOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, currentOwner.getId())
                .filter(member -> member.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: You are not an active member of this company"));

        if (currentOwnerMember.getRole() != CompanyRole.COMPANY_OWNER) {
            throw new UnauthorizedException("Only the current COMPANY_OWNER can initiate ownership transfer");
        }

        if (currentOwner.getId().equals(proposedOwnerUserId)) {
            throw new BadRequestException("You are already the owner of this company");
        }

        CompanyMember proposedOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, proposedOwnerUserId)
                .filter(member -> member.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new BadRequestException("Proposed owner must be an active member of this organization"));

        User proposedUser = proposedOwnerMember.getUser();
        if (!proposedUser.isEnabled() || proposedOwnerMember.getRole() == CompanyRole.COMPANY_OWNER) {
            throw new BadRequestException("Proposed owner must be an eligible active member who is not already the owner");
        }

        // Keep a single pending transfer per company, including legacy transfers from a former owner.
        transferRepository.findByCompanyIdAndStatus(companyId, OwnershipTransferStatus.PENDING)
                .forEach(existing -> {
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
        if (token == null || token.isBlank() || acceptingUser == null || !acceptingUser.isEnabled()) {
            throw new UnauthorizedException("An active designated account is required to accept this transfer");
        }
        CompanyOwnershipTransfer transferCandidate = transferRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent ownership transfer token"));
        Long transferCompanyId = transferCandidate.getCompany().getId();
        Company company = companyRepository.findByIdForUpdate(transferCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        CompanyOwnershipTransfer transfer = transferRepository.findByTokenForUpdate(token)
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
        if (!companyId.equals(transferCompanyId)) {
            throw new BadRequestException("Ownership transfer company changed; retry the operation");
        }
        User oldOwner = transfer.getCurrentOwner();
        User newOwner = acceptingUser;
        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())
                || "SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new BadRequestException("Ownership cannot be transferred for an inactive company");
        }

        // 1. Update old owner membership role to COMPANY_ADMIN
        CompanyMember oldOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, oldOwner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Original owner membership not found"));
        if (oldOwnerMember.getStatus() != com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE
                || oldOwnerMember.getRole() != CompanyRole.COMPANY_OWNER || !oldOwner.isEnabled()) {
            throw new BadRequestException("The initiating owner is no longer eligible to complete this transfer");
        }
        oldOwnerMember.setRole(CompanyRole.COMPANY_ADMIN);
        memberRepository.save(oldOwnerMember);

        // 2. Update new owner membership role to COMPANY_OWNER
        CompanyMember newOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, newOwner.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Proposed owner membership not found"));
        if (newOwnerMember.getStatus() != com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE
                || !newOwner.isEnabled()) {
            throw new BadRequestException("The proposed owner is no longer an eligible active member");
        }
        newOwnerMember.setRole(CompanyRole.COMPANY_OWNER);
        memberRepository.save(newOwnerMember);

        // 3. Update contact person on company entity; company authority remains membership-backed.
        company.setContactPersonName(newOwner.getName());
        company.setContactEmail(newOwner.getEmail());
        companyRepository.save(company);

        transfer.setStatus(OwnershipTransferStatus.ACCEPTED);
        CompanyOwnershipTransfer saved = transferRepository.save(transfer);

        auditLogService.logAction(newOwner.getId(), newOwner.getEmail(), companyId, company.getEmail(), "OWNERSHIP_TRANSFER_COMPLETED", "Company ownership transferred from " + oldOwner.getEmail() + " to " + newOwner.getEmail());

        log.info("Company {} ownership successfully transferred from {} to {}", company.getName(), oldOwner.getEmail(), newOwner.getEmail());
        return mapToResponse(saved);
    }

    @Transactional
    public OwnershipTransferResponse cancelTransfer(Long companyId, User currentOwner) {
        if (currentOwner == null || !currentOwner.isEnabled()) {
            throw new UnauthorizedException("Only an active account can cancel company ownership transfer");
        }
        CompanyMember currentOwnerMember = memberRepository.findByCompanyIdAndUserId(companyId, currentOwner.getId())
                .filter(member -> member.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: You are not an active member of this company"));

        if (currentOwnerMember.getRole() != CompanyRole.COMPANY_OWNER) {
            throw new UnauthorizedException("Only the current COMPANY_OWNER can cancel an ownership transfer");
        }

        CompanyOwnershipTransfer transfer = transferRepository.findFirstByCompanyIdAndStatusOrderByCreatedAtDesc(companyId, OwnershipTransferStatus.PENDING)
                .orElseThrow(() -> new ResourceNotFoundException("No pending ownership transfer found for this company"));

        transfer.setStatus(OwnershipTransferStatus.CANCELLED);
        CompanyOwnershipTransfer saved = transferRepository.save(transfer);

        auditLogService.logAction(currentOwner.getId(), currentOwner.getEmail(), companyId, transfer.getCompany().getEmail(), "OWNERSHIP_TRANSFER_CANCELLED", "Cancelled ownership transfer to " + transfer.getProposedOwner().getEmail());

        log.info("Company {} ownership transfer cancelled by owner {}", transfer.getCompany().getName(), currentOwner.getEmail());
        return mapToResponse(saved);
    }

    @Transactional
    public OwnershipTransferResponse rejectTransfer(String token, User rejectingUser) {
        if (token == null || token.isBlank() || rejectingUser == null || !rejectingUser.isEnabled()) {
            throw new UnauthorizedException("An active designated account is required to decline this transfer");
        }
        CompanyOwnershipTransfer transfer = transferRepository.findByTokenForUpdate(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent ownership transfer token"));

        if (transfer.getStatus() != OwnershipTransferStatus.PENDING) {
            throw new BadRequestException("Ownership transfer is no longer active (Status: " + transfer.getStatus() + ")");
        }

        if (transfer.isExpired()) {
            transfer.setStatus(OwnershipTransferStatus.EXPIRED);
            transferRepository.save(transfer);
            throw new BadRequestException("Ownership transfer link has expired.");
        }

        if (!transfer.getProposedOwner().getId().equals(rejectingUser.getId())) {
            throw new UnauthorizedException("Only the designated proposed owner can decline this ownership transfer");
        }

        transfer.setStatus(OwnershipTransferStatus.REJECTED);
        CompanyOwnershipTransfer saved = transferRepository.save(transfer);

        auditLogService.logAction(rejectingUser.getId(), rejectingUser.getEmail(), transfer.getCompany().getId(), transfer.getCompany().getEmail(), "OWNERSHIP_TRANSFER_REJECTED", "Ownership transfer declined by proposed owner " + rejectingUser.getEmail());

        log.info("Company {} ownership transfer declined by {}", transfer.getCompany().getName(), rejectingUser.getEmail());
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public OwnershipTransferResponse getActiveTransfer(Long companyId, User caller) {
        if (caller == null || !caller.isEnabled()) {
            throw new UnauthorizedException("Authentication required");
        }
        CompanyMember callerMember = memberRepository.findByCompanyIdAndUserId(companyId, caller.getId())
                .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: You are not an active member of this company"));

        if (callerMember.getRole() != CompanyRole.COMPANY_OWNER && callerMember.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new UnauthorizedException("Only company owner or admin can view pending ownership transfer");
        }

        return transferRepository.findFirstByCompanyIdAndStatusOrderByCreatedAtDesc(companyId, OwnershipTransferStatus.PENDING)
                .map(transfer -> {
                    if (transfer.isExpired()) {
                        return null;
                    }
                    return mapToResponse(transfer);
                })
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public OwnershipTransferResponse getTransferDetails(String token) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException("Transfer token is required");
        }
        CompanyOwnershipTransfer transfer = transferRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent ownership transfer token"));

        if (transfer.getStatus() == OwnershipTransferStatus.PENDING && transfer.isExpired()) {
            transfer.setStatus(OwnershipTransferStatus.EXPIRED);
            transferRepository.save(transfer);
        }

        return mapToResponse(transfer);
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
                .status(transfer.getStatus())
                .expiresAt(transfer.getExpiresAt())
                .createdAt(transfer.getCreatedAt())
                .build();
    }
}
