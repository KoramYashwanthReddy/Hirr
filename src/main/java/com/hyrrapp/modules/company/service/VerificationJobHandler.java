package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobType;

/**
 * Strategy interface for executing typed Company Verification background jobs.
 */
public interface VerificationJobHandler {

    boolean supports(VerificationJobType type);

    void handle(VerificationBackgroundJob job) throws Exception;
}
