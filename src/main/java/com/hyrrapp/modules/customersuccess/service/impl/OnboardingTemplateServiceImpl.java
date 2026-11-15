package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateOnboardingTemplateRequest;
import com.hyrrapp.modules.customersuccess.dto.OnboardingTemplateDto;
import com.hyrrapp.modules.customersuccess.dto.OnboardingTemplateMilestoneDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateOnboardingTemplateRequest;
import com.hyrrapp.modules.customersuccess.entity.OnboardingTemplateEntity;
import com.hyrrapp.modules.customersuccess.entity.OnboardingTemplateMilestoneEntity;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.OnboardingTemplateMilestoneRepository;
import com.hyrrapp.modules.customersuccess.repository.OnboardingTemplateRepository;
import com.hyrrapp.modules.customersuccess.service.OnboardingTemplateService;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OnboardingTemplateServiceImpl implements OnboardingTemplateService {

    private final OnboardingTemplateRepository templateRepository;
    private final OnboardingTemplateMilestoneRepository milestoneRepository;
    private final CompanyRelationshipRepository relationshipRepository;
    private final CompanyRepository companyRepository;

    @Override
    @Transactional(readOnly = true)
    public List<OnboardingTemplateDto> listTemplates() {
        return templateRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OnboardingTemplateDto getTemplate(String templateId) {
        OnboardingTemplateEntity entity = templateRepository.findByTemplateId(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Onboarding template not found: " + templateId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public OnboardingTemplateDto createTemplate(CreateOnboardingTemplateRequest request, UserPrincipal principal) {
        String templateId = "TPL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        OnboardingTemplateEntity entity = OnboardingTemplateEntity.builder()
                .templateId(templateId)
                .name(request.getName())
                .description(request.getDescription())
                .applicableSegment(request.getApplicableSegment() != null ? request.getApplicableSegment().toUpperCase() : "ALL")
                .applicableCategory(request.getApplicableCategory() != null ? request.getApplicableCategory().toUpperCase() : "GENERAL")
                .status("DRAFT")
                .version(1)
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        OnboardingTemplateEntity saved = templateRepository.save(entity);

        if (request.getMilestones() != null && !request.getMilestones().isEmpty()) {
            List<OnboardingTemplateMilestoneEntity> milestones = new ArrayList<>();
            int order = 1;
            for (var mReq : request.getMilestones()) {
                String mDefId = "MSD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                OnboardingTemplateMilestoneEntity mEntity = OnboardingTemplateMilestoneEntity.builder()
                        .milestoneDefId(mDefId)
                        .template(saved)
                        .title(mReq.getTitle())
                        .description(mReq.getDescription())
                        .displayOrder(mReq.getDisplayOrder() != null ? mReq.getDisplayOrder() : order++)
                        .requiredFlag(mReq.getRequiredFlag() != null ? mReq.getRequiredFlag() : true)
                        .defaultOwnerRole(mReq.getDefaultOwnerRole() != null ? mReq.getDefaultOwnerRole() : "CUSTOMER_SUCCESS_MANAGER")
                        .offsetDays(mReq.getOffsetDays() != null ? mReq.getOffsetDays() : 7)
                        .category(mReq.getCategory() != null ? mReq.getCategory().toUpperCase() : "SETUP")
                        .createdAt(LocalDateTime.now())
                        .build();
                milestones.add(mEntity);
            }
            milestoneRepository.saveAll(milestones);
            saved.setMilestones(milestones);
        }

        log.info("Created draft onboarding template {} by user {}", templateId, actorId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public OnboardingTemplateDto updateTemplate(String templateId, UpdateOnboardingTemplateRequest request, UserPrincipal principal) {
        OnboardingTemplateEntity entity = templateRepository.findByTemplateId(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Template not found: " + templateId));

        if ("PUBLISHED".equals(entity.getStatus()) && request.getStatus() == null) {
            throw new IllegalStateException("Published templates cannot be modified directly. Create a new version or change status.");
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            entity.setName(request.getName());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getApplicableSegment() != null) {
            entity.setApplicableSegment(request.getApplicableSegment().toUpperCase());
        }
        if (request.getApplicableCategory() != null) {
            entity.setApplicableCategory(request.getApplicableCategory().toUpperCase());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entity.setStatus(request.getStatus().toUpperCase());
        }

        entity.setUpdatedAt(LocalDateTime.now());
        OnboardingTemplateEntity saved = templateRepository.save(entity);
        return toDto(saved);
    }

    @Override
    @Transactional
    public OnboardingTemplateDto publishTemplate(String templateId, UserPrincipal principal) {
        OnboardingTemplateEntity entity = templateRepository.findByTemplateId(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Template not found: " + templateId));

        if (entity.getMilestones() == null || entity.getMilestones().isEmpty()) {
            throw new IllegalStateException("Cannot publish an onboarding template without at least one milestone");
        }

        entity.setStatus("PUBLISHED");
        entity.setUpdatedAt(LocalDateTime.now());
        OnboardingTemplateEntity saved = templateRepository.save(entity);
        log.info("Published onboarding template {} (version {})", templateId, saved.getVersion());
        return toDto(saved);
    }

    @Override
    @Transactional
    public OnboardingTemplateDto retireTemplate(String templateId, UserPrincipal principal) {
        OnboardingTemplateEntity entity = templateRepository.findByTemplateId(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Template not found: " + templateId));

        entity.setStatus("RETIRED");
        entity.setUpdatedAt(LocalDateTime.now());
        OnboardingTemplateEntity saved = templateRepository.save(entity);
        log.info("Retired onboarding template {}", templateId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OnboardingTemplateDto selectTemplateForCompany(Long companyId) {
        // Check if company has a customer-success relationship with a specific segment
        String segment = relationshipRepository.findByCompanyId(companyId)
                .map(rel -> rel.getSegment())
                .orElse("ALL");

        // Try to find published template for segment
        return templateRepository.findFirstByApplicableSegmentAndStatusOrderByVersionDesc(segment, "PUBLISHED")
                .or(() -> templateRepository.findFirstByApplicableSegmentAndStatusOrderByVersionDesc("ALL", "PUBLISHED"))
                .or(() -> templateRepository.findByStatus("PUBLISHED").stream().findFirst())
                .map(this::toDto)
                .orElseThrow(() -> new IllegalStateException("No published onboarding template available for company: " + companyId));
    }

    public OnboardingTemplateDto toDto(OnboardingTemplateEntity entity) {
        List<OnboardingTemplateMilestoneDto> milestoneDtos = entity.getMilestones() != null
                ? entity.getMilestones().stream().map(this::toMilestoneDto).collect(Collectors.toList())
                : List.of();

        return OnboardingTemplateDto.builder()
                .templateId(entity.getTemplateId())
                .name(entity.getName())
                .description(entity.getDescription())
                .applicableSegment(entity.getApplicableSegment())
                .applicableCategory(entity.getApplicableCategory())
                .status(entity.getStatus())
                .version(entity.getVersion())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .milestones(milestoneDtos)
                .build();
    }

    public OnboardingTemplateMilestoneDto toMilestoneDto(OnboardingTemplateMilestoneEntity entity) {
        return OnboardingTemplateMilestoneDto.builder()
                .milestoneDefId(entity.getMilestoneDefId())
                .templateId(entity.getTemplate() != null ? entity.getTemplate().getTemplateId() : null)
                .title(entity.getTitle())
                .description(entity.getDescription())
                .displayOrder(entity.getDisplayOrder())
                .requiredFlag(entity.getRequiredFlag())
                .defaultOwnerRole(entity.getDefaultOwnerRole())
                .offsetDays(entity.getOffsetDays())
                .category(entity.getCategory())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

