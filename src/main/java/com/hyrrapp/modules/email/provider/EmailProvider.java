package com.hyrrapp.modules.email.provider;

import com.hyrrapp.modules.email.dto.EmailProviderResult;
import com.hyrrapp.modules.email.entity.EmailMessage;

public interface EmailProvider {

    EmailProviderResult send(EmailMessage emailMessage);
}
