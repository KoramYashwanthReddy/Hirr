package com.hyrrapp.modules.integration.sync.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.sync.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SynchronizationService {
    SynchronizationRunDto create(UserPrincipal principal, Long instanceId, CreateSynchronizationRunRequest request);
    Page<SynchronizationRunDto> list(UserPrincipal principal, Long instanceId, Pageable pageable);
    SynchronizationRunDto get(UserPrincipal principal, Long instanceId, Long runId);
    SynchronizationRunDto retry(UserPrincipal principal, Long instanceId, Long runId);
    SynchronizationRunDto cancel(UserPrincipal principal, Long instanceId, Long runId);
}
