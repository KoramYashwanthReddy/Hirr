package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.recruitment.dto.RecruitmentCommunicationTemplateDto;
import com.hyrrapp.modules.recruitment.dto.TemplatePreviewResponse;
import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunicationTemplate;

import java.util.List;
import java.util.Map;

public interface RecruitmentTemplateEngine {

    String render(String template, Map<String, Object> variables);

    TemplatePreviewResponse previewTemplate(String templateKey, Long companyId, Map<String, Object> variables);

    RecruitmentCommunicationTemplate resolveTemplate(String templateKey, Long companyId);

    List<RecruitmentCommunicationTemplateDto> getActiveTemplates(Long companyId);
}

