package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.recruitment.dto.RecruitmentCommunicationTemplateDto;
import com.hyrrapp.modules.recruitment.dto.TemplatePreviewResponse;
import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunicationTemplate;
import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationTemplateRepository;
import com.hyrrapp.modules.recruitment.service.RecruitmentTemplateEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitmentTemplateEngineImpl implements RecruitmentTemplateEngine {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{([a-zA-Z0-9_]+)\\}\\}");

    private final RecruitmentCommunicationTemplateRepository templateRepository;

    @Override
    public String render(String template, Map<String, Object> variables) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        if (variables == null) {
            variables = Collections.emptyMap();
        }

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            Object val = variables.get(key);
            String replacement = val != null ? escapeHtml(String.valueOf(val)) : "";
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    @Override
    @Transactional
    public TemplatePreviewResponse previewTemplate(String templateKey, Long companyId, Map<String, Object> variables) {
        RecruitmentCommunicationTemplate template = resolveTemplate(templateKey, companyId);
        String subject = render(template.getSubjectTemplate(), variables);
        String body = render(template.getBodyTemplate(), variables);

        return TemplatePreviewResponse.builder()
                .templateKey(template.getTemplateKey())
                .templateName(template.getTemplateName())
                .subject(subject)
                .renderedBody(body)
                .build();
    }

    @Override
    @Transactional
    public RecruitmentCommunicationTemplate resolveTemplate(String templateKey, Long companyId) {
        if (companyId != null) {
            Optional<RecruitmentCommunicationTemplate> companyTpl = templateRepository.findByTemplateKeyAndCompanyId(templateKey, companyId);
            if (companyTpl.isPresent() && Boolean.TRUE.equals(companyTpl.get().getIsActive())) {
                return companyTpl.get();
            }
        }

        Optional<RecruitmentCommunicationTemplate> defaultTpl = templateRepository.findByTemplateKeyAndIsSystemDefaultTrue(templateKey);
        if (defaultTpl.isPresent() && Boolean.TRUE.equals(defaultTpl.get().getIsActive())) {
            return defaultTpl.get();
        }

        Optional<RecruitmentCommunicationTemplate> anyActive = templateRepository.findFirstByTemplateKeyAndIsActiveTrue(templateKey);
        if (anyActive.isPresent()) {
            return anyActive.get();
        }

        // Seed system default templates if not present
        List<RecruitmentCommunicationTemplate> seeded = seedDefaultTemplates();
        return seeded.stream()
                .filter(t -> t.getTemplateKey().equalsIgnoreCase(templateKey))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Recruitment communication template not found for key: " + templateKey));
    }

    @Override
    @Transactional
    public List<RecruitmentCommunicationTemplateDto> getActiveTemplates(Long companyId) {
        List<RecruitmentCommunicationTemplate> templates = templateRepository.findActiveTemplatesForCompany(companyId);
        if (templates.isEmpty()) {
            templates = seedDefaultTemplates();
        }
        return templates.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    private List<RecruitmentCommunicationTemplate> seedDefaultTemplates() {
        List<RecruitmentCommunicationTemplate> defaults = List.of(
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("APP_STATUS_UPDATE")
                        .templateName("Application Status Update")
                        .category(CommunicationCategory.APPLICATION_STATUS)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Update on your application for {{jobTitle}} at {{companyName}}")
                        .bodyTemplate("Hello {{candidateName}},\n\nYour application status for {{jobTitle}} has been updated to: {{status}}.\n\nNotes: {{notes}}\n\nBest regards,\n{{companyName}} Talent Team")
                        .supportedVariables("candidateName,jobTitle,companyName,status,notes")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("INTERVIEW_INVITATION")
                        .templateName("Interview Invitation")
                        .category(CommunicationCategory.INTERVIEW_INVITATION)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Interview Invitation: {{jobTitle}} with {{companyName}}")
                        .bodyTemplate("Dear {{candidateName}},\n\nYou are invited to an interview for the position of {{jobTitle}}.\n\nDate: {{interviewDate}}\nTime: {{interviewTime}} ({{interviewTimezone}})\nFormat: {{interviewFormat}}\nLink/Location: {{interviewLink}}\n\nPlease confirm your availability.\n\nSincerely,\n{{companyName}}")
                        .supportedVariables("candidateName,jobTitle,companyName,interviewDate,interviewTime,interviewTimezone,interviewFormat,interviewLink")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("INTERVIEW_SCHEDULE_CHANGE")
                        .templateName("Interview Rescheduled")
                        .category(CommunicationCategory.INTERVIEW_SCHEDULE_CHANGE)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Interview Rescheduled: {{jobTitle}} with {{companyName}}")
                        .bodyTemplate("Dear {{candidateName}},\n\nYour interview for {{jobTitle}} has been rescheduled.\n\nNew Date: {{interviewDate}}\nNew Time: {{interviewTime}} ({{interviewTimezone}})\nLink/Location: {{interviewLink}}\nReason: {{rescheduleReason}}\n\nSincerely,\n{{companyName}}")
                        .supportedVariables("candidateName,jobTitle,companyName,interviewDate,interviewTime,interviewTimezone,interviewLink,rescheduleReason")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("INTERVIEW_CANCELLATION")
                        .templateName("Interview Cancelled")
                        .category(CommunicationCategory.INTERVIEW_CANCELLATION)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Interview Cancelled: {{jobTitle}} with {{companyName}}")
                        .bodyTemplate("Dear {{candidateName}},\n\nYour scheduled interview for {{jobTitle}} has been cancelled.\n\nReason: {{cancellationReason}}\n\nWe will reach out with any updates regarding next steps.\n\nSincerely,\n{{companyName}}")
                        .supportedVariables("candidateName,jobTitle,companyName,cancellationReason")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("INTERVIEW_REMINDER")
                        .templateName("Interview Reminder")
                        .category(CommunicationCategory.INTERVIEW_REMINDER)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Upcoming Interview Reminder: {{jobTitle}} with {{companyName}}")
                        .bodyTemplate("Hello {{candidateName}},\n\nThis is a reminder for your upcoming interview for {{jobTitle}}.\n\nDate: {{interviewDate}}\nTime: {{interviewTime}} ({{interviewTimezone}})\nLink/Location: {{interviewLink}}\n\nBest regards,\n{{companyName}}")
                        .supportedVariables("candidateName,jobTitle,companyName,interviewDate,interviewTime,interviewTimezone,interviewLink")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("OFFER_NOTIFICATION")
                        .templateName("Employment Offer Extended")
                        .category(CommunicationCategory.OFFER_NOTIFICATION)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Employment Offer Extended: {{jobTitle}} at {{companyName}}")
                        .bodyTemplate("Dear {{candidateName}},\n\nWe are delighted to extend a formal employment offer for {{jobTitle}} at {{companyName}}.\n\nPlease review your offer in the portal before the deadline: {{offerDeadline}}.\n\nCongratulations,\n{{companyName}} Hiring Team")
                        .supportedVariables("candidateName,jobTitle,companyName,offerDeadline")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("PRE_HIRE_VERIFICATION")
                        .templateName("Pre-Hire Onboarding Verification")
                        .category(CommunicationCategory.PRE_HIRE_VERIFICATION)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Pre-Hire Verification Initiated: {{jobTitle}} at {{companyName}}")
                        .bodyTemplate("Dear {{candidateName}},\n\nCongratulations on accepting the offer! We have initiated pre-hire onboarding verification.\n\nPlease upload your verification documents in your onboarding portal.\n\nTarget Start Date: {{targetStartDate}}\n\nBest regards,\n{{companyName}}")
                        .supportedVariables("candidateName,jobTitle,companyName,targetStartDate")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("PRE_HIRE_ADDITIONAL_INFO")
                        .templateName("Additional Verification Evidence Needed")
                        .category(CommunicationCategory.PRE_HIRE_ADDITIONAL_INFO)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Action Required: Additional Verification Information for {{jobTitle}}")
                        .bodyTemplate("Dear {{candidateName}},\n\nYour reviewer has requested additional documentation for: {{requirementName}}.\n\nFeedback: {{reviewNotes}}\n\nPlease visit your onboarding portal to upload the required files.\n\nSincerely,\n{{companyName}}")
                        .supportedVariables("candidateName,jobTitle,companyName,requirementName,reviewNotes")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("FINAL_HIRING_CONFIRMATION")
                        .templateName("Final Hiring Confirmation")
                        .category(CommunicationCategory.FINAL_HIRING_CONFIRMATION)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Welcome to {{companyName}}! Final Hiring Confirmed")
                        .bodyTemplate("Dear {{candidateName}},\n\nCongratulations! All pre-hire onboarding prerequisites have been fulfilled and your hiring is officially confirmed.\n\nWelcome to the team!\n\nSincerely,\n{{companyName}}")
                        .supportedVariables("candidateName,companyName")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build(),
                RecruitmentCommunicationTemplate.builder()
                        .templateKey("GENERAL_CORRESPONDENCE")
                        .templateName("General Candidate Message")
                        .category(CommunicationCategory.GENERAL_CORRESPONDENCE)
                        .channel(CommunicationChannel.BOTH)
                        .subjectTemplate("Message regarding your application for {{jobTitle}} at {{companyName}}")
                        .bodyTemplate("Hello {{candidateName}},\n\n{{customMessage}}\n\nBest regards,\n{{senderName}}\n{{companyName}}")
                        .supportedVariables("candidateName,jobTitle,companyName,customMessage,senderName")
                        .version(1)
                        .isActive(true)
                        .isSystemDefault(true)
                        .build()
        );
        return templateRepository.saveAll(defaults);
    }

    private RecruitmentCommunicationTemplateDto mapToDto(RecruitmentCommunicationTemplate template) {
        return RecruitmentCommunicationTemplateDto.builder()
                .id(template.getId())
                .companyId(template.getCompanyId())
                .templateKey(template.getTemplateKey())
                .templateName(template.getTemplateName())
                .category(template.getCategory())
                .channel(template.getChannel())
                .subjectTemplate(template.getSubjectTemplate())
                .bodyTemplate(template.getBodyTemplate())
                .supportedVariables(template.getSupportedVariables())
                .version(template.getVersion())
                .isActive(template.getIsActive())
                .isSystemDefault(template.getIsSystemDefault())
                .createdAt(template.getCreatedAt())
                .updatedAt(template.getUpdatedAt())
                .build();
    }

    private String escapeHtml(String input) {
        if (input == null || input.isEmpty()) return "";
        StringBuilder out = new StringBuilder(Math.max(16, input.length()));
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#x27;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}

