package com.hyrrapp.common.observability.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.pattern.CompositeConverter;

/**
 * Enterprise Logback composite converter that masks sensitive data, secrets,
 * credit cards, passwords, authorization headers, and Razorpay credentials
 * from console and JSON log event streams.
 */
public class SensitiveDataMaskingConverter extends CompositeConverter<ILoggingEvent> {

    @Override
    protected String transform(ILoggingEvent event, String in) {
        if (in == null || in.isEmpty()) {
            return in;
        }
        return SensitiveDataRedactor.redact(in);
    }
}

