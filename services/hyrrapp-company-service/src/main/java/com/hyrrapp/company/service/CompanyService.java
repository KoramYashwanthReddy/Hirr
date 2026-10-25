package com.hyrrapp.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.company.dto.CompanyDtos.*;
import com.hyrrapp.company.entity.*;
import com.hyrrapp.company.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository memberRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final CompanyAuditEventRepository auditEventRepository;
    private final CompanyAccessGuard accessGuard;

    @Transactional
    public CompanyResponse createCompany(CreateCompanyRequest request, Long creatorUserId) {
        if (creatorUserId == null) {
            throw new UnauthorizedException("Creator user ID is required");
        }

        String domain = request.getDomain().trim().toLowerCase();
        if (companyRepository.existsByDomainIgnoreCaseAndDeletedFalse(domain)) {
            throw new DuplicateResourceException("Company with domain '" + domain + "' already exists");
        }

        Company company = Company.builder()
                .name(request.getName().trim())
                .domain(domain)
                .website(request.getWebsite())
                .industry(request.getIndustry())
                .companySize(request.getCompanySize())
                .email(request.getEmail())
                .phone(request.getPhone())
                .address(request.getAddress())
                .country(request.getCountry())
                .state(request.getState())
                .city(request.getCity())
                .postalCode(request.getPostalCode())
                .description(request.getDescription())
                .status("ACTIVE")
                .verificationStatus("UNVERIFIED")
                .deleted(false)
                .build();

        Company savedCompany = companyRepository.save(company);

        // 1. Assign creator as authoritative COMPANY_OWNER
        CompanyMember ownerMember = CompanyMember.builder()
                .companyId(savedCompany.getId())
                .userId(creatorUserId)
                .role(CompanyRole.COMPANY_OWNER)
                .status("ACTIVE")
                .jobTitle("Founder / Owner")
                .build();
        memberRepository.save(ownerMember);

        // 2. Auto-provision canonical Default Workspace
        Workspace defaultWorkspace = Workspace.builder()
                .companyId(savedCompany.getId())
                .name("Default Workspace")
                .slug("default")
                .description("Primary workspace for recruitment operations")
                .status("ACTIVE")
                .isDefault(true)
                .maxMembers(50)
                .build();
        Workspace savedWorkspace = workspaceRepository.save(defaultWorkspace);

        // 3. Assign creator as WORKSPACE_ADMIN in default workspace
        WorkspaceMember workspaceMember = WorkspaceMember.builder()
                .workspaceId(savedWorkspace.getId())
                .companyId(savedCompany.getId())
                .userId(creatorUserId)
                .role(WorkspaceRole.WORKSPACE_ADMIN)
                .status("ACTIVE")
                .build();
        workspaceMemberRepository.save(workspaceMember);

        // 4. Log audit event
        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(savedCompany.getId())
                .workspaceId(savedWorkspace.getId())
                .actorUserId(creatorUserId)
                .action("COMPANY_CREATED")
                .details("Created company '" + savedCompany.getName() + "' and auto-provisioned default workspace")
                .build());

        log.info("Successfully created Company ID: {} with Default Workspace ID: {} by User ID: {}",
                savedCompany.getId(), savedWorkspace.getId(), creatorUserId);

        return CompanyResponse.fromEntity(savedCompany);
    }

    @Transactional
    public CompanyResponse updateProfile(Long companyId, UpdateCompanyProfileRequest request, Long actorUserId) {
        accessGuard.enforceCompanyMembership(companyId, actorUserId, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        Company company = companyRepository.findByIdAndDeletedFalse(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + companyId));

        if (request.getName() != null) company.setName(request.getName().trim());
        if (request.getWebsite() != null) company.setWebsite(request.getWebsite());
        if (request.getLogoUrl() != null) company.setLogoUrl(request.getLogoUrl());
        if (request.getIndustry() != null) company.setIndustry(request.getIndustry());
        if (request.getCompanySize() != null) company.setCompanySize(request.getCompanySize());
        if (request.getEmail() != null) company.setEmail(request.getEmail());
        if (request.getPhone() != null) company.setPhone(request.getPhone());
        if (request.getAddress() != null) company.setAddress(request.getAddress());
        if (request.getCountry() != null) company.setCountry(request.getCountry());
        if (request.getState() != null) company.setState(request.getState());
        if (request.getCity() != null) company.setCity(request.getCity());
        if (request.getPostalCode() != null) company.setPostalCode(request.getPostalCode());
        if (request.getDescription() != null) company.setDescription(request.getDescription());
        if (request.getPrimaryBrandColor() != null) company.setPrimaryBrandColor(request.getPrimaryBrandColor());
        if (request.getSecondaryBrandColor() != null) company.setSecondaryBrandColor(request.getSecondaryBrandColor());
        if (request.getLegalRegisteredName() != null) company.setLegalRegisteredName(request.getLegalRegisteredName());
        if (request.getBusinessRegistrationNo() != null) company.setBusinessRegistrationNo(request.getBusinessRegistrationNo());
        if (request.getTaxIdEin() != null) company.setTaxIdEin(request.getTaxIdEin());
        if (request.getFoundedYear() != null) company.setFoundedYear(request.getFoundedYear());

        Company updated = companyRepository.save(company);

        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(companyId)
                .actorUserId(actorUserId)
                .action("COMPANY_PROFILE_UPDATED")
                .details("Updated profile details for company " + company.getName())
                .build());

        return CompanyResponse.fromEntity(updated);
    }

    public CompanyResponse getCompany(Long companyId, Long actorUserId) {
        accessGuard.enforceCompanyMembership(companyId, actorUserId);
        Company company = companyRepository.findByIdAndDeletedFalse(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + companyId));
        return CompanyResponse.fromEntity(company);
    }

    public List<CompanyResponse> getMyCompanies(Long actorUserId) {
        List<CompanyMember> memberships = memberRepository.findAllByUserId(actorUserId);
        return memberships.stream()
                .map(m -> companyRepository.findByIdAndDeletedFalse(m.getCompanyId()))
                .filter(java.util.Optional::isPresent)
                .map(opt -> CompanyResponse.fromEntity(opt.get()))
                .collect(Collectors.toList());
    }

    public List<CompanyMemberResponse> getMembers(Long companyId, Long actorUserId) {
        accessGuard.enforceCompanyMembership(companyId, actorUserId);
        return memberRepository.findAllByCompanyId(companyId).stream()
                .map(CompanyMemberResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public CompanyMemberResponse transferOwnership(Long companyId, Long newOwnerUserId, Long currentOwnerUserId) {
        accessGuard.enforceCompanyMembership(companyId, currentOwnerUserId, CompanyRole.COMPANY_OWNER);

        if (newOwnerUserId.equals(currentOwnerUserId)) {
            throw new BadRequestException("New owner user ID must be different from current owner");
        }

        CompanyMember targetMember = memberRepository.findByCompanyIdAndUserId(companyId, newOwnerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Target user is not an active member of this company"));

        if (!"ACTIVE".equalsIgnoreCase(targetMember.getStatus())) {
            throw new BadRequestException("Target member must be active to receive ownership");
        }

        // Downgrade existing owner to COMPANY_ADMIN
        CompanyMember currentOwner = memberRepository.findByCompanyIdAndUserId(companyId, currentOwnerUserId).get();
        currentOwner.setRole(CompanyRole.COMPANY_ADMIN);
        memberRepository.save(currentOwner);

        // Promote new owner to COMPANY_OWNER
        targetMember.setRole(CompanyRole.COMPANY_OWNER);
        CompanyMember promoted = memberRepository.save(targetMember);

        auditEventRepository.save(CompanyAuditEvent.builder()
                .companyId(companyId)
                .actorUserId(currentOwnerUserId)
                .action("OWNERSHIP_TRANSFERRED")
                .details("Transferred ownership from user " + currentOwnerUserId + " to user " + newOwnerUserId)
                .build());

        log.info("Ownership of Company {} transferred from User {} to User {}", companyId, currentOwnerUserId, newOwnerUserId);
        return CompanyMemberResponse.fromEntity(promoted);
    }
}
