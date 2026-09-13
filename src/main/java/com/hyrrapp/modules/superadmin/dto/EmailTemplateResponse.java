package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.modules.superadmin.entity.EmailTemplate;

import java.time.LocalDateTime;

public class EmailTemplateResponse {

    private Long id;
    private String templateKey;
    private String name;
    private String description;
    private String category;
    private String subject;
    private String htmlContent;
    private String availableVariables;
    private boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public EmailTemplateResponse() {
    }

    public static EmailTemplateResponse fromEntity(EmailTemplate entity) {
        if (entity == null) return null;
        EmailTemplateResponse dto = new EmailTemplateResponse();
        dto.setId(entity.getId());
        dto.setTemplateKey(entity.getTemplateKey());
        dto.setName(entity.getName());
        dto.setDescription(entity.getDescription());
        dto.setCategory(entity.getCategory());
        dto.setSubject(entity.getSubject());
        dto.setHtmlContent(entity.getHtmlContent());
        dto.setAvailableVariables(entity.getAvailableVariables());
        dto.setActive(entity.isActive());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setUpdatedAt(entity.getUpdatedAt());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTemplateKey() {
        return templateKey;
    }

    public void setTemplateKey(String templateKey) {
        this.templateKey = templateKey;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getHtmlContent() {
        return htmlContent;
    }

    public void setHtmlContent(String htmlContent) {
        this.htmlContent = htmlContent;
    }

    public String getAvailableVariables() {
        return availableVariables;
    }

    public void setAvailableVariables(String availableVariables) {
        this.availableVariables = availableVariables;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
