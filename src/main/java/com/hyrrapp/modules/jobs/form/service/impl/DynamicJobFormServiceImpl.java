package com.hyrrapp.modules.jobs.form.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantSecurityAuditLogger;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.jobs.form.dto.*;
import com.hyrrapp.modules.jobs.form.document.FormSnapshot;
import com.hyrrapp.modules.jobs.form.document.FormVersionSnapshot;
import com.hyrrapp.modules.jobs.form.enums.ConditionOperator;
import com.hyrrapp.modules.jobs.form.enums.JobFormFieldType;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import com.hyrrapp.modules.jobs.form.store.FormJsonStore;
import com.hyrrapp.modules.jobs.form.store.FormVersionJsonStore;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicJobFormServiceImpl implements DynamicJobFormService {

    private static final int MAX_FIELDS_PER_FORM = 50;
    private static final int MAX_OPTIONS_PER_FIELD = 25;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");
    private static final Pattern URL_PATTERN = Pattern.compile("^(https?://).+");

    private final FormJsonStore jobFormRepository;
    private final FormVersionJsonStore jobFormVersionRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;
    private final ObjectProvider<TenantSecurityAuditLogger> auditLoggerProvider;

    @Override
    @Transactional
    public JobFormDto createForm(Long companyId, Long jobId, JobFormDto dto, String username) {
        if (jobId != null) {
            verifyJobOwnership(companyId, jobId);
        }

        List<JobFormFieldDto> fields = dto.getFields() != null ? dto.getFields() : getDefaultStandardFields();
        validateFieldSchema(fields);

        FormSnapshot form = FormSnapshot.builder()
                .companyId(companyId)
                .jobId(jobId)
                .name(dto.getName() != null && !dto.getName().isBlank() ? dto.getName() : "Custom Application Form")
                .description(dto.getDescription())
                .isTemplate(Boolean.TRUE.equals(dto.getIsTemplate()))
                .templateCategory(dto.getTemplateCategory())
                .currentDraftVersion(1)
                .publishedVersion(null)
                .createdBy(username)
                .build();

        FormSnapshot savedForm = jobFormRepository.save(form);

        FormVersionSnapshot draftVersion = FormVersionSnapshot.builder()
                .formId(savedForm.getId())
                .versionNumber(1)
                .status(JobFormVersionStatus.DRAFT)
                .schemaJson(serializeFields(fields))
                .publishedAt(null)
                .publishedBy(null)
                .build();

        jobFormVersionRepository.save(draftVersion);


        log.info("Created draft application form id={} for companyId={}, jobId={}", savedForm.getId(), companyId, jobId);
        return mapToDto(savedForm, fields);
    }

    @Override
    @Transactional(readOnly = true)
    public JobFormDto getForm(Long companyId, Long formId) {
        FormSnapshot form = getFormAndVerifyTenant(companyId, formId);
        List<JobFormFieldDto> fields = loadCurrentDraftFields(form);
        return mapToDto(form, fields);
    }

    @Override
    @Transactional
    public JobFormDto getFormForJob(Long companyId, Long jobId) {
        verifyJobOwnership(companyId, jobId);
        Optional<FormSnapshot> existing = companyId != null
                ? jobFormRepository.findByCompanyIdAndJobId(companyId, jobId)
                : jobFormRepository.findByJobId(jobId);
        if (existing.isPresent()) {
            FormSnapshot form = existing.get();
            List<JobFormFieldDto> fields = loadCurrentDraftFields(form);
            return mapToDto(form, fields);
        }

        // Auto-initialize standard application form draft for this job
        JobPosting job = jobPostingRepository.findById(jobId).orElse(null);
        String formName = job != null ? job.getTitle() + " — Application Form" : "Standard Application Form";

        JobFormDto newDto = JobFormDto.builder()
                .name(formName)
                .description("Standard candidate application form with resume, skills, and qualifications")
                .isTemplate(false)
                .fields(getDefaultStandardFields())
                .build();

        return createForm(companyId, jobId, newDto, "SYSTEM");
    }

    @Override
    @Transactional
    public JobFormDto updateDraftForm(Long companyId, Long formId, List<JobFormFieldDto> fields, String username) {
        FormSnapshot form = getFormAndVerifyTenant(companyId, formId);
        validateFieldSchema(fields);

        // Find or create current draft version
        FormVersionSnapshot draftVersion = jobFormVersionRepository
                .findByFormIdAndVersionNumber(form.getId(), form.getCurrentDraftVersion())
                .orElseGet(() -> FormVersionSnapshot.builder()
                        .formId(form.getId())
                        .versionNumber(form.getCurrentDraftVersion())
                        .status(JobFormVersionStatus.DRAFT)
                        .build());

        draftVersion.setStatus(JobFormVersionStatus.DRAFT);
        draftVersion.setSchemaJson(serializeFields(fields));
        jobFormVersionRepository.save(draftVersion);

        form.setUpdatedAt(LocalDateTime.now());
        jobFormRepository.save(form);


        log.info("Updated draft form id={} version={} by user={}", formId, form.getCurrentDraftVersion(), username);
        return mapToDto(form, fields);
    }

    @Override
    @Transactional
    public JobFormVersionDto publishForm(Long companyId, Long formId, String username) {
        FormSnapshot form = getFormAndVerifyTenant(companyId, formId);
        Integer draftVersionNumber = form.getCurrentDraftVersion();

        FormVersionSnapshot draftVersion = jobFormVersionRepository
                .findByFormIdAndVersionNumber(form.getId(), draftVersionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Draft version " + draftVersionNumber + " not found for form " + formId));

        List<JobFormFieldDto> fields = deserializeFields(draftVersion.getSchemaJson());
        validateFieldSchema(fields);

        // 1. Mark draft as PUBLISHED (immutable)
        draftVersion.setStatus(JobFormVersionStatus.PUBLISHED);
        draftVersion.setPublishedAt(LocalDateTime.now());
        draftVersion.setPublishedBy(username);
        FormVersionSnapshot published = jobFormVersionRepository.save(draftVersion);

        // 2. Update parent form published version
        form.setPublishedVersion(draftVersionNumber);

        // 3. Increment currentDraftVersion and clone schema for next editable draft
        int nextDraftVersion = draftVersionNumber + 1;
        form.setCurrentDraftVersion(nextDraftVersion);
        jobFormRepository.save(form);

        FormVersionSnapshot nextDraft = FormVersionSnapshot.builder()
                .formId(form.getId())
                .versionNumber(nextDraftVersion)
                .status(JobFormVersionStatus.DRAFT)
                .schemaJson(draftVersion.getSchemaJson()) // Clone fields
                .build();
        jobFormVersionRepository.save(nextDraft);


        // 4. Invalidate Redis Cache
        if (form.getJobId() != null) {
            CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
            if (cacheService != null) {
                cacheService.invalidateJobCache(companyId, form.getJobId());
            }
        }

        // 5. Emit Outbox Event
        TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
        if (outboxService != null) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("formId", form.getId());
            payload.put("companyId", companyId);
            payload.put("jobId", form.getJobId());
            payload.put("publishedVersion", draftVersionNumber);
            payload.put("publishedBy", username);
            payload.put("fieldCount", fields.size());

            EventEnvelope envelope = EventEnvelope.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("job.form.published")
                    .aggregateType("JOB_FORM")
                    .aggregateId(String.valueOf(form.getId()))
                    .tenantId(companyId)
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .occurredAt(java.time.Instant.now())
                    .build();

            outboxService.recordEnvelope(envelope);
        }

        // 6. Security Audit
        TenantSecurityAuditLogger auditLogger = auditLoggerProvider.getIfAvailable();
        if (auditLogger != null) {
            auditLogger.logTenantEvent(
                    TenantSecurityAuditLogger.EventType.TENANT_CONTEXT_RESOLVED,
                    companyId,
                    username,
                    TenantSecurityAuditLogger.Outcome.SUCCESS,
                    "Published form version " + draftVersionNumber + " for formId=" + form.getId(),
                    null);
        }

        log.info("Successfully published form id={} version={} by user={}", formId, draftVersionNumber, username);
        return mapVersionToDto(published, fields);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobFormVersionDto> getFormVersions(Long companyId, Long formId) {
        FormSnapshot form = getFormAndVerifyTenant(companyId, formId);
        List<FormVersionSnapshot> versions = jobFormVersionRepository.findByFormIdOrderByVersionNumberDesc(form.getId());
        return versions.stream()
                .map(v -> mapVersionToDto(v, deserializeFields(v.getSchemaJson())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public JobFormVersionDto getFormVersion(Long companyId, Long formId, Integer versionNumber) {
        FormSnapshot form = getFormAndVerifyTenant(companyId, formId);
        FormVersionSnapshot version = jobFormVersionRepository.findByFormIdAndVersionNumber(form.getId(), versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Form version " + versionNumber + " not found for form " + formId));
        return mapVersionToDto(version, deserializeFields(version.getSchemaJson()));
    }

    @Override
    @Transactional(readOnly = true)
    public JobFormVersionDto getPublishedVersionForJob(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));
        String jobStatus = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "ACTIVE";
        if ("ARCHIVED".equals(jobStatus) || "DELETED".equals(jobStatus)) {
            throw new ResourceNotFoundException("JobPosting", "id", jobId);
        }

        JobFormVersionDto snapshotVersion = findPublishedSnapshot(job.getFormSchema());
        if (snapshotVersion != null) {
            return snapshotVersion;
        }

        Optional<FormSnapshot> formOpt = jobFormRepository.findByJobId(jobId);
        if (formOpt.isEmpty() || formOpt.get().getPublishedVersion() == null) {
            // Return fallback default standard published form version
            List<JobFormFieldDto> defaults = getDefaultStandardFields();
            return JobFormVersionDto.builder()
                    .formId(formOpt.map(FormSnapshot::getId).orElse(0L))
                    .versionNumber(1)
                    .status(JobFormVersionStatus.PUBLISHED)
                    .fields(defaults)
                    .publishedAt(LocalDateTime.now())
                    .publishedBy("SYSTEM")
                    .build();
        }

        FormSnapshot form = formOpt.get();
        FormVersionSnapshot published = jobFormVersionRepository
                .findByFormIdAndVersionNumber(form.getId(), form.getPublishedVersion())
                .orElseThrow(() -> new ResourceNotFoundException("Published version " + form.getPublishedVersion() + " missing for form " + form.getId()));

        return mapVersionToDto(published, deserializeFields(published.getSchemaJson()));
    }

    private JobFormVersionDto findPublishedSnapshot(JsonNode formSchema) {
        if (formSchema == null || !formSchema.path("forms").isArray()) return null;
        for (JsonNode form : formSchema.path("forms")) {
            int publishedNumber = form.path("publishedVersion").asInt(0);
            if (publishedNumber <= 0) continue;
            for (JsonNode version : form.path("versions")) {
                if (version.path("versionNumber").asInt(0) != publishedNumber) continue;
                if (!"PUBLISHED".equals(version.path("status").asText())) continue;
                JsonNode schema = version.path("schema");
                if (!schema.isArray()) {
                    throw new BadRequestException("Published form snapshot has an invalid field schema");
                }
                List<JobFormFieldDto> fields = objectMapper.convertValue(schema,
                        new TypeReference<List<JobFormFieldDto>>() {});
                JobFormVersionDto.JobFormVersionDtoBuilder builder = JobFormVersionDto.builder()
                        .id(version.path("id").isNumber() ? version.path("id").asLong() : null)
                        .formId(form.path("id").isNumber() ? form.path("id").asLong() : null)
                        .versionNumber(publishedNumber)
                        .status(JobFormVersionStatus.PUBLISHED)
                        .fields(fields)
                        .publishedBy(version.path("publishedBy").asText(null));
                if (version.hasNonNull("publishedAt")) {
                    builder.publishedAt(LocalDateTime.parse(version.path("publishedAt").asText()));
                }
                return builder.build();
            }
            throw new ResourceNotFoundException("Published form snapshot version " + publishedNumber + " is missing");
        }
        return null;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobFormDto> getAvailableTemplates(Long companyId) {
        List<FormSnapshot> templates = jobFormRepository.findAvailableTemplates(companyId);
        List<JobFormDto> dtos = new ArrayList<>();

        for (FormSnapshot t : templates) {
            List<JobFormFieldDto> fields = loadCurrentDraftFields(t);
            dtos.add(mapToDto(t, fields));
        }

        if (dtos.isEmpty()) {
            dtos.addAll(getBuiltInTemplateDtos());
        }
        return dtos;
    }

    @Override
    @Transactional
    public JobFormDto createFormFromTemplate(Long companyId, Long jobId, Long templateId, String formName, String username) {
        if (jobId != null) {
            verifyJobOwnership(companyId, jobId);
        }

        List<JobFormFieldDto> sourceFields;
        String name = formName != null && !formName.isBlank() ? formName : "New Job Application Form";

        Optional<FormSnapshot> templateOpt = jobFormRepository.findById(templateId);
        if (templateOpt.isPresent()) {
            FormSnapshot template = templateOpt.get();
            if (!Boolean.TRUE.equals(template.getIsTemplate())
                    || (template.getCompanyId() != null && !template.getCompanyId().equals(companyId))) {
                throw new ResourceNotFoundException("Application form template not found for company " + companyId);
            }
            sourceFields = loadCurrentDraftFields(template);
        } else {
            sourceFields = getDefaultStandardFields();
        }

        JobFormDto createDto = JobFormDto.builder()
                .name(name)
                .isTemplate(false)
                .fields(sourceFields)
                .build();

        return createForm(companyId, jobId, createDto, username);
    }

    @Override
    @Transactional(readOnly = true)
    public JobFormValidationResultDto validateSubmission(Long jobId, Long formVersionId, Map<String, Object> answers) {
        Map<String, Object> submittedAnswers = answers != null ? answers : Collections.emptyMap();

        FormVersionSnapshot version;
        if (formVersionId != null && formVersionId > 0) {
            Optional<JobPosting> job = jobPostingRepository.findById(jobId);
            if (job.isPresent() && job.get().getFormSchema() != null
                    && job.get().getFormSchema().path("forms").isArray()
                    && !job.get().getFormSchema().path("forms").isEmpty()) {
                for (JsonNode form : job.get().getFormSchema().path("forms")) {
                    for (JsonNode candidate : form.path("versions")) {
                        if (!candidate.path("id").isNumber() || candidate.path("id").asLong() != formVersionId) continue;
                        JsonNode schema = candidate.path("schema");
                        if (!schema.isArray()) {
                            throw new BadRequestException("Form version snapshot has an invalid field schema");
                        }
                        List<JobFormFieldDto> fields = objectMapper.convertValue(schema,
                                new TypeReference<List<JobFormFieldDto>>() {});
                        return validateAgainstFieldList(fields, submittedAnswers);
                    }
                }
                throw new ResourceNotFoundException("Form version " + formVersionId + " does not belong to job " + jobId);
            }
            version = jobFormVersionRepository.findById(formVersionId)
                    .orElseThrow(() -> new ResourceNotFoundException("Form version not found with id: " + formVersionId));
            FormSnapshot owningForm = jobFormRepository.findById(version.getFormId())
                    .orElseThrow(() -> new ResourceNotFoundException("Form version not found with id: " + formVersionId));
            if (!Objects.equals(owningForm.getJobId(), jobId)
                    || (job.isPresent() && !Objects.equals(owningForm.getCompanyId(), job.get().getCompanyId()))) {
                throw new ResourceNotFoundException("Form version " + formVersionId + " does not belong to job " + jobId);
            }
        } else {
            // Fallback to active published version for this job
            JobFormVersionDto pubDto = getPublishedVersionForJob(jobId);
            return validateAgainstFieldList(pubDto.getFields(), submittedAnswers);
        }

        List<JobFormFieldDto> fields = deserializeFields(version.getSchemaJson());
        return validateAgainstFieldList(fields, submittedAnswers);
    }

    private JobFormValidationResultDto validateAgainstFieldList(List<JobFormFieldDto> fields, Map<String, Object> submittedAnswers) {
        Map<String, String> errors = new HashMap<>();
        Map<String, Object> sanitized = new HashMap<>();

        Set<String> knownKeys = fields.stream().map(JobFormFieldDto::getFieldKey).collect(Collectors.toSet());

        // 1. Reject unknown extra fields submitted to prevent parameter injection
        for (String submittedKey : submittedAnswers.keySet()) {
            if (!knownKeys.contains(submittedKey)) {
                errors.put(submittedKey, "Unrecognized field key for this form version");
            }
        }

        // 2. Evaluate conditional visibility and validate visible fields
        for (JobFormFieldDto field : fields) {
            boolean isVisible = evaluateConditionalVisibility(field, submittedAnswers);

            if (!isVisible) {
                // If conditionally hidden, do not require or process answer
                continue;
            }

            Object value = submittedAnswers.get(field.getFieldKey());

            if (field.isRequired() && (value == null || (value instanceof String s && s.trim().isEmpty()))) {
                errors.put(field.getFieldKey(), field.getLabel() + " is a required field");
                continue;
            }

            if (value != null) {
                validateFieldValue(field, value, errors, sanitized);
            }
        }

        return JobFormValidationResultDto.builder()
                .valid(errors.isEmpty())
                .errors(errors)
                .sanitizedAnswers(sanitized)
                .build();
    }

    private boolean evaluateConditionalVisibility(JobFormFieldDto field, Map<String, Object> answers) {
        FieldConditionalRule rule = field.getConditionalRule();
        if (rule == null || rule.getDependsOnFieldKey() == null || rule.getOperator() == null) {
            return true; // No conditions, always visible
        }

        Object parentVal = answers.get(rule.getDependsOnFieldKey());
        String parentStr = parentVal != null ? String.valueOf(parentVal).trim() : null;

        ConditionOperator op = rule.getOperator();
        String expected = rule.getExpectedValue() != null ? rule.getExpectedValue().trim() : "";
        List<String> expectedList = rule.getExpectedValues() != null ? rule.getExpectedValues() : Collections.emptyList();

        return switch (op) {
            case EQUALS -> parentStr != null && parentStr.equalsIgnoreCase(expected);
            case NOT_EQUALS -> parentStr == null || !parentStr.equalsIgnoreCase(expected);
            case CONTAINS -> parentStr != null && parentStr.toLowerCase().contains(expected.toLowerCase());
            case NOT_CONTAINS -> parentStr == null || !parentStr.toLowerCase().contains(expected.toLowerCase());
            case IN -> parentStr != null && (expectedList.contains(parentStr) || expectedList.stream().anyMatch(e -> e.equalsIgnoreCase(parentStr)));
            case NOT_IN -> parentStr == null || (!expectedList.contains(parentStr) && expectedList.stream().noneMatch(e -> e.equalsIgnoreCase(parentStr)));
            case IS_EMPTY -> parentStr == null || parentStr.isEmpty();
            case IS_NOT_EMPTY -> parentStr != null && !parentStr.isEmpty();
            case GREATER_THAN -> compareNumeric(parentStr, expected) > 0;
            case LESS_THAN -> compareNumeric(parentStr, expected) < 0;
        };
    }

    private int compareNumeric(String val, String target) {
        try {
            double v = Double.parseDouble(val);
            double t = Double.parseDouble(target);
            return Double.compare(v, t);
        } catch (Exception e) {
            return 0;
        }
    }

    private void validateFieldValue(JobFormFieldDto field, Object value, Map<String, String> errors, Map<String, Object> sanitized) {
        String strVal = String.valueOf(value).trim();
        JobFormFieldType type = field.getFieldType();

        switch (type) {
            case EMAIL -> {
                if (!EMAIL_PATTERN.matcher(strVal).matches()) {
                    errors.put(field.getFieldKey(), "Invalid email address format");
                } else {
                    sanitized.put(field.getFieldKey(), strVal.toLowerCase());
                }
            }
            case URL -> {
                if (!URL_PATTERN.matcher(strVal).matches()) {
                    errors.put(field.getFieldKey(), "URL must start with http:// or https://");
                } else {
                    sanitized.put(field.getFieldKey(), strVal);
                }
            }
            case NUMBER -> {
                try {
                    double num = Double.parseDouble(strVal);
                    FieldValidationRules rules = field.getValidationRules();
                    if (rules != null) {
                        if (rules.getMinValue() != null && num < rules.getMinValue()) {
                            errors.put(field.getFieldKey(), "Value must be at least " + rules.getMinValue());
                        }
                        if (rules.getMaxValue() != null && num > rules.getMaxValue()) {
                            errors.put(field.getFieldKey(), "Value must not exceed " + rules.getMaxValue());
                        }
                    }
                    sanitized.put(field.getFieldKey(), num);
                } catch (NumberFormatException e) {
                    errors.put(field.getFieldKey(), "Value must be a valid number");
                }
            }
            case SINGLE_CHOICE, DROPDOWN -> {
                List<String> options = field.getOptions() != null ? field.getOptions() : Collections.emptyList();
                String resolvedVal = strVal;
                if (options.stream().anyMatch(o -> o.equalsIgnoreCase("Yes")) && options.stream().anyMatch(o -> o.equalsIgnoreCase("No"))) {
                    if ("true".equalsIgnoreCase(strVal) || "1".equals(strVal) || "y".equalsIgnoreCase(strVal) || "authorized".equalsIgnoreCase(strVal) || strVal.toLowerCase().startsWith("yes")) {
                        resolvedVal = options.stream().filter(o -> o.equalsIgnoreCase("Yes")).findFirst().orElse("Yes");
                    } else if ("false".equalsIgnoreCase(strVal) || "0".equals(strVal) || "n".equalsIgnoreCase(strVal) || strVal.toLowerCase().startsWith("no")) {
                        resolvedVal = options.stream().filter(o -> o.equalsIgnoreCase("No")).findFirst().orElse("No");
                    }
                }
                final String checkVal = resolvedVal;
                boolean matches = options.stream().anyMatch(opt -> opt.equalsIgnoreCase(checkVal));
                if (!matches && !checkVal.isEmpty()) {
                    errors.put(field.getFieldKey(), "Selected option is not allowed. Choose from: " + options);
                } else {
                    sanitized.put(field.getFieldKey(), resolvedVal);
                }
            }
            case MULTIPLE_CHOICE -> {
                List<String> options = field.getOptions() != null ? field.getOptions() : Collections.emptyList();
                List<String> selectedList = parseMultiChoice(value);
                for (String sel : selectedList) {
                    if (options.stream().noneMatch(opt -> opt.equalsIgnoreCase(sel))) {
                        errors.put(field.getFieldKey(), "Option '" + sel + "' is not permitted");
                    }
                }
                sanitized.put(field.getFieldKey(), selectedList);
            }
            case BOOLEAN -> {
                boolean boolVal = Boolean.parseBoolean(strVal) || "1".equals(strVal) || "yes".equalsIgnoreCase(strVal);
                sanitized.put(field.getFieldKey(), boolVal);
            }
            default -> {
                FieldValidationRules rules = field.getValidationRules();
                if (rules != null) {
                    if (rules.getMinLength() != null && strVal.length() < rules.getMinLength()) {
                        errors.put(field.getFieldKey(), "Minimum length is " + rules.getMinLength() + " characters");
                    }
                    if (rules.getMaxLength() != null && strVal.length() > rules.getMaxLength()) {
                        errors.put(field.getFieldKey(), "Maximum length is " + rules.getMaxLength() + " characters");
                    }
                    if (rules.getRegexPattern() != null && !rules.getRegexPattern().isBlank()) {
                        try {
                            if (!Pattern.compile(rules.getRegexPattern()).matcher(strVal).matches()) {
                                errors.put(field.getFieldKey(), "Input does not match required format");
                            }
                        } catch (Exception ignored) {}
                    }
                }
                sanitized.put(field.getFieldKey(), strVal);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> parseMultiChoice(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).collect(Collectors.toList());
        }
        if (value instanceof String s) {
            return Arrays.stream(s.split(","))
                    .map(String::trim)
                    .filter(x -> !x.isEmpty())
                    .collect(Collectors.toList());
        }
        return Collections.emptyList();
    }

    private void validateFieldSchema(List<JobFormFieldDto> fields) {
        if (fields == null || fields.isEmpty()) {
            throw new BadRequestException("Form must contain at least one question or field");
        }
        if (fields.size() > MAX_FIELDS_PER_FORM) {
            throw new BadRequestException("Form cannot exceed " + MAX_FIELDS_PER_FORM + " fields (provided: " + fields.size() + ")");
        }

        Set<String> fieldKeys = new HashSet<>();
        Map<String, String> dependencyGraph = new HashMap<>();

        for (JobFormFieldDto f : fields) {
            if (f.getFieldKey() == null || f.getFieldKey().trim().isEmpty()) {
                throw new BadRequestException("Field key cannot be blank");
            }
            String key = f.getFieldKey().trim();
            if (!fieldKeys.add(key)) {
                throw new BadRequestException("Duplicate field key detected: '" + key + "'. Keys must be unique.");
            }
            if (f.getLabel() == null || f.getLabel().trim().isEmpty()) {
                throw new BadRequestException("Field label is required for key: " + key);
            }
            if (f.getFieldType() == null) {
                throw new BadRequestException("Field type is required for key: " + key);
            }
            if (f.getFieldType().requiresOptions()) {
                if (f.getOptions() == null || f.getOptions().isEmpty()) {
                    throw new BadRequestException("Choice and dropdown questions require at least one option (key: " + key + ")");
                }
                if (f.getOptions().size() > MAX_OPTIONS_PER_FIELD) {
                    throw new BadRequestException("Field options cannot exceed " + MAX_OPTIONS_PER_FIELD + " for key: " + key);
                }
            }

            if (f.getConditionalRule() != null && f.getConditionalRule().getDependsOnFieldKey() != null) {
                String parentKey = f.getConditionalRule().getDependsOnFieldKey().trim();
                dependencyGraph.put(key, parentKey);
            }
        }

        // Validate conditional dependencies: parent must exist and cannot have cyclic loops
        for (Map.Entry<String, String> entry : dependencyGraph.entrySet()) {
            String child = entry.getKey();
            String parent = entry.getValue();

            if (!fieldKeys.contains(parent)) {
                throw new BadRequestException("Conditional question '" + child + "' references non-existent field key: '" + parent + "'");
            }
            if (child.equalsIgnoreCase(parent)) {
                throw new BadRequestException("Field '" + child + "' cannot conditionally depend on itself");
            }

            // Direct cyclic check (A -> B -> A)
            if (child.equalsIgnoreCase(dependencyGraph.get(parent))) {
                throw new BadRequestException("Cyclic conditional dependency detected between '" + child + "' and '" + parent + "'");
            }
        }
    }

    private FormSnapshot getFormAndVerifyTenant(Long companyId, Long formId) {
        FormSnapshot form = jobFormRepository.findById(formId)
                .orElseThrow(() -> new ResourceNotFoundException("Application form not found with id: " + formId));

        if (companyId != null && form.getCompanyId() != null && !form.getCompanyId().equals(companyId)) {
            throw new ResourceNotFoundException("Form " + formId + " does not belong to company " + companyId);
        }
        return form;
    }

    private void verifyJobOwnership(Long companyId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));

        if (companyId != null && job.getCompanyId() != null && !job.getCompanyId().equals(companyId)) {
            throw new ResourceNotFoundException("Job " + jobId + " does not belong to company " + companyId);
        }
    }

    private List<JobFormFieldDto> loadCurrentDraftFields(FormSnapshot form) {
        Integer draftVer = form.getCurrentDraftVersion() != null ? form.getCurrentDraftVersion() : 1;
        Optional<FormVersionSnapshot> versionOpt = jobFormVersionRepository.findByFormIdAndVersionNumber(form.getId(), draftVer);
        return versionOpt.map(v -> deserializeFields(v.getSchemaJson())).orElseGet(this::getDefaultStandardFields);
    }

    private String serializeFields(List<JobFormFieldDto> fields) {
        try {
            return objectMapper.writeValueAsString(fields);
        } catch (Exception e) {
            log.error("Failed to serialize form fields", e);
            throw new BadRequestException("Failed to encode form schema JSON");
        }
    }

    private List<JobFormFieldDto> deserializeFields(String json) {
        if (json == null || json.trim().isEmpty()) {
            return getDefaultStandardFields();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<JobFormFieldDto>>() {});
        } catch (Exception e) {
            log.error("Failed to deserialize form fields", e);
            return getDefaultStandardFields();
        }
    }

    private List<JobFormFieldDto> getDefaultStandardFields() {
        return List.of(
                JobFormFieldDto.builder()
                        .fieldKey("full_name")
                        .label("Full Legal Name")
                        .fieldType(JobFormFieldType.SHORT_TEXT)
                        .required(true)
                        .placeholder("Enter your full name")
                        .displayOrder(1)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("candidate_email")
                        .label("Email Address")
                        .fieldType(JobFormFieldType.EMAIL)
                        .required(true)
                        .placeholder("name@example.com")
                        .displayOrder(2)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("candidate_phone")
                        .label("Contact Number")
                        .fieldType(JobFormFieldType.PHONE)
                        .required(true)
                        .placeholder("+91 98765 43210")
                        .displayOrder(3)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("resume_doc")
                        .label("Resume / Curriculum Vitae")
                        .fieldType(JobFormFieldType.FILE_UPLOAD)
                        .required(true)
                        .helpText("PDF, DOCX up to 10MB")
                        .displayOrder(4)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("work_authorization")
                        .label("Are you legally authorized to work in this location?")
                        .fieldType(JobFormFieldType.SINGLE_CHOICE)
                        .required(true)
                        .options(List.of("Yes", "No"))
                        .displayOrder(5)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("sponsorship_needed")
                        .label("Will you now or in the future require visa sponsorship?")
                        .fieldType(JobFormFieldType.SINGLE_CHOICE)
                        .required(true)
                        .options(List.of("Yes", "No"))
                        .conditionalRule(FieldConditionalRule.builder()
                                .dependsOnFieldKey("work_authorization")
                                .operator(ConditionOperator.EQUALS)
                                .expectedValue("Yes")
                                .build())
                        .displayOrder(6)
                        .build()
        );
    }

    private List<JobFormDto> getBuiltInTemplateDtos() {
        return List.of(
                JobFormDto.builder()
                        .id(-1L)
                        .name("Standard Job Application")
                        .description("Default recruitment form with resume upload and work eligibility check")
                        .isTemplate(true)
                        .templateCategory("STANDARD")
                        .fields(getDefaultStandardFields())
                        .build(),
                JobFormDto.builder()
                        .id(-2L)
                        .name("Software Engineering Application")
                        .description("Technical engineering role form with GitHub URL, coding languages, and system design experience")
                        .isTemplate(true)
                        .templateCategory("ENGINEERING")
                        .fields(List.of(
                                JobFormFieldDto.builder().fieldKey("full_name").label("Full Name").fieldType(JobFormFieldType.SHORT_TEXT).required(true).displayOrder(1).build(),
                                JobFormFieldDto.builder().fieldKey("candidate_email").label("Email").fieldType(JobFormFieldType.EMAIL).required(true).displayOrder(2).build(),
                                JobFormFieldDto.builder().fieldKey("github_url").label("GitHub / Portfolio Profile").fieldType(JobFormFieldType.URL).required(false).placeholder("https://github.com/username").displayOrder(3).build(),
                                JobFormFieldDto.builder().fieldKey("primary_stack").label("Primary Programming Languages").fieldType(JobFormFieldType.MULTIPLE_CHOICE).required(true).options(List.of("Java", "Go", "Python", "TypeScript", "C++", "Rust")).displayOrder(4).build(),
                                JobFormFieldDto.builder().fieldKey("years_experience").label("Years of Professional Experience").fieldType(JobFormFieldType.NUMBER).required(true).displayOrder(5).build()
                        ))
                        .build()
        );
    }

    private JobFormDto mapToDto(FormSnapshot form, List<JobFormFieldDto> fields) {
        return JobFormDto.builder()
                .id(form.getId())
                .companyId(form.getCompanyId())
                .jobId(form.getJobId())
                .name(form.getName())
                .description(form.getDescription())
                .isTemplate(form.getIsTemplate())
                .templateCategory(form.getTemplateCategory())
                .currentDraftVersion(form.getCurrentDraftVersion())
                .publishedVersion(form.getPublishedVersion())
                .fields(fields)
                .createdBy(form.getCreatedBy())
                .createdAt(form.getCreatedAt())
                .updatedAt(form.getUpdatedAt())
                .build();
    }

    private JobFormVersionDto mapVersionToDto(FormVersionSnapshot version, List<JobFormFieldDto> fields) {
        return JobFormVersionDto.builder()
                .id(version.getId())
                .formId(version.getFormId())
                .versionNumber(version.getVersionNumber())
                .status(version.getStatus())
                .fields(fields)
                .publishedAt(version.getPublishedAt())
                .publishedBy(version.getPublishedBy())
                .createdAt(version.getCreatedAt())
                .updatedAt(version.getUpdatedAt())
                .build();
    }
}
