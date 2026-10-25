package com.hyrrapp.common.observability.tracing;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;
import java.util.Optional;

/**
 * TaskDecorator propagating both MDC context and active TraceContext (TraceSpan & CorrelationId)
 * to background async thread pools with guaranteed cleanup upon worker completion (Module 23).
 */
public class TraceContextDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> mdcContext = MDC.getCopyOfContextMap();
        Optional<TraceSpan> activeSpan = TraceContext.currentSpan();
        String activeCorrelationId = TraceContext.getCorrelationId();

        return () -> {
            try {
                if (mdcContext != null) {
                    MDC.setContextMap(mdcContext);
                }
                activeSpan.ifPresent(TraceContext::setCurrentSpan);
                if (activeCorrelationId != null && !activeCorrelationId.isBlank()) {
                    TraceContext.setCorrelationId(activeCorrelationId);
                }
                runnable.run();
            } finally {
                TraceContext.clear();
                MDC.clear();
            }
        };
    }
}
