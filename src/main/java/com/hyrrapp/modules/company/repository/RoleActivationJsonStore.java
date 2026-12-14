package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.ActivationStatus;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.RoleActivationProfile;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class RoleActivationJsonStore {
    private final CompanyMemberRepository members;
    private final CompanyInvitationRepository invitations;
    private final UserJsonDocumentMapper mapper;

    public Optional<RoleActivationProfile> findById(Long activationId) {
        return members.findByActivationId(activationId).flatMap(this::read);
    }

    @Transactional
    public Optional<RoleActivationProfile> findByIdForUpdate(Long activationId) {
        return members.findByActivationId(activationId)
                .flatMap(member -> members.findByIdForUpdate(member.getId()))
                .flatMap(this::read);
    }

    public Optional<RoleActivationProfile> findByInvitationId(Long invitationId) {
        return members.findByActivationInvitationId(invitationId).flatMap(this::read);
    }

    public Optional<RoleActivationProfile> findByInvitationIdAndUserId(Long invitationId, Long userId) {
        return findByInvitationId(invitationId)
                .filter(profile -> profile.getUser() != null && userId.equals(profile.getUser().getId()));
    }

    public Optional<RoleActivationProfile> findByUserIdAndCompanyId(Long userId, Long companyId) {
        return members.findByCompanyIdAndUserId(companyId, userId).flatMap(this::read);
    }

    public Optional<RoleActivationProfile> findByUserIdAndCompanyIdAndStatus(Long userId, Long companyId,
                                                                               ActivationStatus status) {
        return findByUserIdAndCompanyId(userId, companyId)
                .filter(profile -> profile.getStatus() == status);
    }

    public List<RoleActivationProfile> findAllByUserId(Long userId) {
        return members.findByUserId(userId).stream().map(this::read).flatMap(Optional::stream).toList();
    }

    public List<RoleActivationProfile> findAllByStatusAndUpdatedAtBeforeAndResumeEmailSentAtIsNull(
            ActivationStatus status, LocalDateTime cutoff) {
        return members.findIdleActivations(status.name(), cutoff).stream()
                .map(this::read).flatMap(Optional::stream).toList();
    }

    @Transactional
    public RoleActivationProfile save(RoleActivationProfile profile) {
        if (profile.getUser() == null || profile.getCompany() == null || profile.getInvitation() == null)
            throw new IllegalArgumentException("Activation requires user, company, and invitation");
        CompanyInvitation invitation = profile.getInvitation();
        CompanyMember member = members.findByCompanyIdAndUserId(profile.getCompany().getId(), profile.getUser().getId())
                .map(existing -> members.findByIdForUpdate(existing.getId()).orElseThrow())
                .orElseGet(() -> members.save(CompanyMember.builder()
                        .company(profile.getCompany()).user(profile.getUser()).role(profile.getTargetRole())
                        .status(CompanyMemberStatus.PENDING).invitedBy(invitation.getInvitedBy())
                        .department(invitation.getDepartment())
                        .accessType(invitation.getAccessType() != null ? invitation.getAccessType() : "FULL")
                        .permissions(invitation.getPermissions()).build()));
        Map<String, Object> data = new HashMap<>(member.getActivationData());
        if (profile.getId() == null) {
            Object oldId = data.get("id");
            profile.setId(oldId instanceof Number number ? number.longValue() : member.getId());
        }
        if (profile.getCreatedAt() == null) profile.setCreatedAt(LocalDateTime.now());
        profile.setUpdatedAt(LocalDateTime.now());
        data.putAll(mapper.write(profile, "company", "invitation"));
        data.put("id", profile.getId());
        data.put("invitationId", invitation.getId());
        member.setActivationData(data);
        members.save(member);
        return profile;
    }

    private Optional<RoleActivationProfile> read(CompanyMember member) {
        Map<String, Object> data = member.getActivationData();
        if (data == null || !data.containsKey("status")) return Optional.empty();
        RoleActivationProfile profile = mapper.read(data, RoleActivationProfile.class);
        profile.setUser(member.getUser());
        profile.setCompany(member.getCompany());
        profile.setId(data.get("id") instanceof Number number ? number.longValue() : member.getId());
        if (profile.getTargetRole() == null) profile.setTargetRole(member.getRole());
        Object invitationId = data.containsKey("invitationId")
                ? data.get("invitationId") : data.get("invitation_id");
        if (!(invitationId instanceof Number number)) return Optional.empty();
        return invitations.findById(number.longValue()).map(invitation -> {
            profile.setInvitation(invitation);
            return profile;
        });
    }
}
