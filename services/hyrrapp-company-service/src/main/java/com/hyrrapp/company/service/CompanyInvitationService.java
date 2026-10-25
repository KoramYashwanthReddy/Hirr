package com.hyrrapp.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.company.dto.CompanyDtos.InvitationResponse;
import com.hyrrapp.company.dto.CompanyDtos.InviteMemberRequest;
import com.hyrrapp.company.entity.*;
import com.hyrrapp.company.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyInvitationService {

    private final CompanyInvitationRepository invitationRepository;
    private final CompanyMemberRepository memberRepository;
    private final CompanyAccessGuard accessGuard;
    private final CompanyAuditEventRepository auditEventRepository;

    @Transactional
    public InvitationResponse inviteMember(Long companyId, InviteMemberRequest request, Long actorUserId) {
        accessGuard.enforceCompanyMembership(companyId, actorUserId, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        String email = request.getEmail().trim().toLowerCase();

        // Check if active pending invitation exists
        Optional<CompanyInvitation> existingOpt = invitationRepository.findByCompanyIdAndEmailAndStatus(companyId, email, "PENDING");
        if (existingOpt.isPresent() && existingOpt.get().getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("An active invitation already exists for email: " + email);
        }

        String rawToken = UUID.randomUUID().toString();
        String tokenHash = hashToken(rawToken);

        CompanyInvitation invitation = CompanyInvitation.builder()
                .companyId(companyId)
                .email(email)
                .role(request.getRole())
                .tokenHash(tokenHash)
                .status("PENDING")
                .invitedByUserId(actorUserId)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        CompanyInvitation saved = invitationRepository.save(invitation);

        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(companyId)
                .actorUserId(actorUserId)
                .action("MEMBER_INVITED")
                .details("Invited email " + email + " as role " + request.getRole())
                .build());

        log.info("Created team invitation for email {} in Company {}", email, companyId);

        return InvitationResponse.builder()
                .id(saved.getId())
                .companyId(saved.getCompanyId())
                .email(saved.getEmail())
                .role(saved.getRole())
                .status(saved.getStatus())
                .expiresAt(saved.getExpiresAt())
                .createdAt(saved.getCreatedAt())
                .invitationToken(rawToken)
                .build();
    }

    @Transactional
    public CompanyMember acceptInvitation(String rawToken, Long acceptingUserId) {
        if (rawToken == null || acceptingUserId == null) {
            throw new BadRequestException("Invitation token and user ID are required");
        }

        String tokenHash = hashToken(rawToken.trim());
        CompanyInvitation invitation = invitationRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or expired invitation token"));

        if (!"PENDING".equalsIgnoreCase(invitation.getStatus())) {
            throw new BadRequestException("Invitation has already been " + invitation.getStatus().toLowerCase());
        }

        if (invitation.getExpiresAt().isBefore(LocalDateTime.now())) {
            invitation.setStatus("EXPIRED");
            invitationRepository.save(invitation);
            throw new BadRequestException("Invitation has expired");
        }

        // Check if member already exists in company
        Optional<CompanyMember> existingMember = memberRepository.findByCompanyIdAndUserId(invitation.getCompanyId(), acceptingUserId);
        CompanyMember resultMember;

        if (existingMember.isPresent()) {
            resultMember = existingMember.get();
            resultMember.setStatus("ACTIVE");
            resultMember.setRole(invitation.getRole());
            memberRepository.save(resultMember);
        } else {
            CompanyMember newMember = CompanyMember.builder()
                    .companyId(invitation.getCompanyId())
                    .userId(acceptingUserId)
                    .role(invitation.getRole())
                    .status("ACTIVE")
                    .build();
            resultMember = memberRepository.save(newMember);
        }

        invitation.setStatus("ACCEPTED");
        invitation.setAcceptedAt(LocalDateTime.now());
        invitationRepository.save(invitation);

        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(invitation.getCompanyId())
                .actorUserId(acceptingUserId)
                .action("INVITATION_ACCEPTED")
                .details("User " + acceptingUserId + " accepted invitation as " + invitation.getRole())
                .build());

        log.info("User {} successfully accepted invitation for Company {}", acceptingUserId, invitation.getCompanyId());
        return resultMember;
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
}
