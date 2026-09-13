package com.hyrrapp.modules.automation.engine;

public interface EventProcessor {

    int processPendingEvents();

    int processRetryableExecutions();
}
