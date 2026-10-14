package com.hyrrapp.modules.integration.imports.service;

import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.imports.entity.ImportItem;
import com.hyrrapp.modules.integration.imports.entity.ExternalResourceMapping;
import com.hyrrapp.modules.integration.imports.model.*;
import com.hyrrapp.modules.integration.imports.repository.*;
import com.hyrrapp.modules.integration.sync.entity.SynchronizationRun;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor
public class RecruitmentImportService {
    private final ExternalResourceMappingRepository mappingRepository;
    private final ImportItemRepository itemRepository;
    private final JobPostingRepository jobRepository;
    private final CompanyRepository companyRepository;

    @Transactional
    public ImportResult importRecord(SynchronizationRun run, IntegrationInstance instance, Map<?, ?> raw) {
        String operation = run.getOperation();
        ImportResourceType type = resourceType(operation);
        String externalId = text(raw.get("id"));
        if (externalId == null) return record(run, instance, type, "unknown", ImportItemStatus.FAILED, null, "MISSING_EXTERNAL_ID", "Provider record has no stable identifier");
        if (type != ImportResourceType.JOB) {
            return record(run, instance, type, externalId, ImportItemStatus.UNSUPPORTED, null, "RESOURCE_NOT_SUPPORTED", "This HirrApp domain does not safely support importing " + type.name().toLowerCase(Locale.ROOT) + " records");
        }
        if (instance.getCompanyId() == null || !companyRepository.existsById(instance.getCompanyId())) {
            return record(run, instance, type, externalId, ImportItemStatus.FAILED, null, "COMPANY_NOT_FOUND", "The integration is not associated with a valid company");
        }
        Optional<ExternalResourceMapping> existing = mappingRepository.findByInstanceIdAndResourceTypeAndExternalResourceId(instance.getId(), type, externalId);
        if (existing.isPresent()) {
            existing.get().setLastImportedAt(LocalDateTime.now());
            mappingRepository.save(existing.get());
            return record(run, instance, type, externalId, ImportItemStatus.DUPLICATE, existing.get().getInternalResourceId(), "ALREADY_MAPPED", "External job was already imported; no duplicate was created");
        }
        String title = text(raw.get("name"));
        if (title == null) return record(run, instance, type, externalId, ImportItemStatus.FAILED, null, "MISSING_REQUIRED_FIELD", "External job title is required");

        JobPosting job = JobPosting.builder()
                .companyId(instance.getCompanyId()).company(companyName(instance.getCompanyId()))
                .title(title).description(text(raw.get("content")))
                .location(nestedText(raw, "location", "name"))
                .department(firstNestedName(raw.get("departments")))
                .employmentType(text(raw.get("employment_type")))
                .status("DRAFT").postedBy(run.getInitiatedBy())
                .build();
        JobPosting saved = jobRepository.saveAndFlush(job);
        mappingRepository.saveAndFlush(ExternalResourceMapping.builder()
                .providerId(instance.getProviderId()).instanceId(instance.getId()).resourceType(type)
                .externalResourceId(externalId).internalResourceType("JOB_POSTING").internalResourceId(saved.getId())
                .companyId(instance.getCompanyId()).lastImportedAt(LocalDateTime.now()).build());
        return record(run, instance, type, externalId, ImportItemStatus.IMPORTED, saved.getId(), "IMPORTED", "External job imported as a draft");
    }

    private ImportResult record(SynchronizationRun run, IntegrationInstance instance, ImportResourceType type, String id, ImportItemStatus status, Long internalId, String code, String message) {
        itemRepository.save(ImportItem.builder().runId(run.getId()).instanceId(instance.getId()).resourceType(type.name()).externalResourceId(id).status(status).internalResourceId(internalId).reasonCode(code).safeMessage(message).build());
        return new ImportResult(status, internalId);
    }
    private String companyName(Long id) { return companyRepository.findById(id).map(c -> c.getName()).orElse("Imported company"); }
    private ImportResourceType resourceType(String operation) { return switch (operation) { case "READ_JOBS" -> ImportResourceType.JOB; case "READ_CANDIDATES" -> ImportResourceType.CANDIDATE; default -> ImportResourceType.APPLICATION; }; }
    private String text(Object value) { if (value == null) return null; String s = String.valueOf(value).trim(); return s.isBlank() ? null : s.substring(0, Math.min(s.length(), 2000)); }
    private String nestedText(Map<?, ?> raw, String parent, String child) { Object value = raw.get(parent); return value instanceof Map<?, ?> m ? text(m.get(child)) : null; }
    private String firstNestedName(Object value) { if (value instanceof Collection<?> c && !c.isEmpty() && c.iterator().next() instanceof Map<?, ?> m) return text(m.get("name")); return null; }

    public record ImportResult(ImportItemStatus status, Long internalResourceId) { }
}
