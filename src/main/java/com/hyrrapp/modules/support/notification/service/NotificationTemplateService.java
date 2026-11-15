package com.hyrrapp.modules.support.notification.service;

import com.hyrrapp.modules.support.notification.dto.*;

import java.util.List;

public interface NotificationTemplateService {
    List<NotificationTemplateDto> getAllTemplates(String category, String status);
    NotificationTemplateDto getTemplateById(String templateId);
    NotificationTemplateDto getTemplateByKey(String templateKey);
    NotificationTemplateDto createTemplate(CreateTemplateRequest request, String performedBy);
    NotificationTemplateDto updateTemplate(String templateId, UpdateTemplateRequest request, String performedBy);
    NotificationTemplateDto publishTemplate(String templateId, PublishTemplateRequest request, String performedBy);
    TemplatePreviewResponse previewTemplate(TemplatePreviewRequest request);
}

