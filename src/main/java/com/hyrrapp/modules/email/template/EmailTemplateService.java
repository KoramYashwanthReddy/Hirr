package com.hyrrapp.modules.email.template;

import com.hyrrapp.modules.email.entity.EmailType;

import java.util.Map;

public interface EmailTemplateService {

    String render(EmailType emailType, Map<String, Object> variables);

    String getDefaultSubject(EmailType emailType, Map<String, Object> variables);
}
