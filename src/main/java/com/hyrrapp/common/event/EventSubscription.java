package com.hyrrapp.common.event;

import java.lang.annotation.*;

/**
 * Annotation for subscribing Spring bean methods to specific domain/integration events.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface EventSubscription {

    /** Event type expression or exact name (e.g. "job.published", "application.*") */
    String eventType();

    /** Supported schema version */
    int version() default 1;

    /** If true, dispatch to this subscriber asynchronously */
    boolean async() default false;
}
