package com.hyrrapp.modules.jobs.form.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.modules.jobs.form.document.FormVersionSnapshot;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/** Version entries stored inside the owning form's JSONB aggregate. */
@Component
@RequiredArgsConstructor
public class FormVersionJsonStore {
    private final FormJsonStore forms;
    private final ObjectMapper mapper;

    public Optional<FormVersionSnapshot> findById(Long id) {
        return forms.allForms().stream().flatMap(form -> findByFormIdOrderByVersionNumberDesc(form.getId()).stream())
                .filter(version -> id.equals(version.getId())).findFirst();
    }

    public Optional<FormVersionSnapshot> findByFormIdAndVersionNumber(Long formId, Integer versionNumber) {
        return findByFormIdOrderByVersionNumberDesc(formId).stream()
                .filter(version -> versionNumber.equals(version.getVersionNumber())).findFirst();
    }

    public Optional<FormVersionSnapshot> findByFormIdAndStatus(Long formId, JobFormVersionStatus status) {
        return findByFormIdOrderByVersionNumberDesc(formId).stream()
                .filter(version -> status == version.getStatus()).findFirst();
    }

    public List<FormVersionSnapshot> findByFormIdOrderByVersionNumberDesc(Long formId) {
        return forms.versionNodes(formId).stream().map(node -> read(node, formId))
                .sorted(Comparator.comparing(FormVersionSnapshot::getVersionNumber).reversed()).toList();
    }

    public List<FormVersionSnapshot> findByFormIdIn(Collection<Long> ids) {
        return ids.stream().flatMap(id -> findByFormIdOrderByVersionNumberDesc(id).stream()).toList();
    }

    public long countByFormId(Long formId) {
        return findByFormIdOrderByVersionNumberDesc(formId).size();
    }

    @Transactional
    public FormVersionSnapshot save(FormVersionSnapshot version) {
        if (version.getId() == null) version.setId(ThreadLocalRandom.current().nextLong(1, 1L << 53));
        LocalDateTime now = LocalDateTime.now();
        if (version.getCreatedAt() == null) version.setCreatedAt(now);
        version.setUpdatedAt(now);
        if (version.getStatus() == null) version.setStatus(JobFormVersionStatus.DRAFT);
        forms.mutate(version.getFormId(), form -> {
            ArrayNode entries = form.withArray("versions");
            ObjectNode replacement = mapper.createObjectNode();
            replacement.put("id", version.getId());
            replacement.put("versionNumber", version.getVersionNumber());
            replacement.put("status", version.getStatus().name());
            replacement.set("schema", parseSchema(version.getSchemaJson()));
            if (version.getPublishedAt() != null) replacement.put("publishedAt", version.getPublishedAt().toString());
            if (version.getPublishedBy() != null) replacement.put("publishedBy", version.getPublishedBy());
            replacement.put("createdAt", version.getCreatedAt().toString());
            replacement.put("updatedAt", version.getUpdatedAt().toString());
            for (int index = 0; index < entries.size(); index++) {
                JsonNode previous = entries.get(index);
                if (previous.path("id").asLong() == version.getId()
                        || previous.path("versionNumber").asInt() == version.getVersionNumber()) {
                    if ("PUBLISHED".equals(previous.path("status").asText())
                            && !previous.path("schema").equals(replacement.path("schema"))) {
                        throw new IllegalStateException("Published form versions are immutable");
                    }
                    entries.set(index, replacement);
                    return;
                }
            }
            entries.add(replacement);
        });
        return version;
    }

    private FormVersionSnapshot read(JsonNode node, Long formId) {
        return FormVersionSnapshot.builder()
                .id(node.path("id").asLong()).formId(formId)
                .versionNumber(node.path("versionNumber").asInt())
                .status(JobFormVersionStatus.valueOf(node.path("status").asText("DRAFT")))
                .schemaJson(node.path("schema").toString())
                .publishedAt(node.hasNonNull("publishedAt") ? LocalDateTime.parse(node.path("publishedAt").asText()) : null)
                .publishedBy(node.path("publishedBy").asText(null))
                .createdAt(node.hasNonNull("createdAt") ? LocalDateTime.parse(node.path("createdAt").asText()) : null)
                .updatedAt(node.hasNonNull("updatedAt") ? LocalDateTime.parse(node.path("updatedAt").asText()) : null)
                .build();
    }

    private JsonNode parseSchema(String schema) {
        if (schema == null) return mapper.getNodeFactory().nullNode();
        try { return mapper.readTree(schema); }
        catch (Exception ex) { throw new IllegalArgumentException("Invalid form schema JSON", ex); }
    }
}
