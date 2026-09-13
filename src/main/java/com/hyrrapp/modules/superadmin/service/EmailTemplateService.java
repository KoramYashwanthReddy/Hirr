package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.modules.superadmin.dto.CreateEmailTemplateRequest;
import com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse;
import com.hyrrapp.modules.superadmin.dto.SendTestEmailRequest;
import com.hyrrapp.modules.superadmin.dto.UpdateEmailTemplateRequest;

import java.util.List;

public interface EmailTemplateService {

    List<EmailTemplateResponse> getEmailTemplates(String search, String category);

    EmailTemplateResponse getEmailTemplateById(Long id);

    EmailTemplateResponse createEmailTemplate(CreateEmailTemplateRequest request);

    EmailTemplateResponse updateEmailTemplate(Long id, UpdateEmailTemplateRequest request);

    EmailTemplateResponse toggleEmailTemplateStatus(Long id);

    void deleteEmailTemplate(Long id);

    void sendTestEmail(Long id, SendTestEmailRequest request);

    void initDefaultTemplates();
}
