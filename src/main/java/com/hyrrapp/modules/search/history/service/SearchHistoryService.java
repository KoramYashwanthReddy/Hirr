package com.hyrrapp.modules.search.history.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.history.dto.SearchHistoryDtos.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface SearchHistoryService {

    SearchExecutionHistoryDto recordExecution(UserPrincipal principal, RecordSearchExecutionRequest request);

    Page<SearchExecutionHistoryDto> getHistory(
            UserPrincipal principal,
            String domain,
            String status,
            String query,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable
    );

    SearchExecutionHistoryDto getHistoryDetails(UserPrincipal principal, String executionId);

    ReExecuteHistoryResponse reExecute(UserPrincipal principal, String executionId, Pageable pageable);

    void deleteHistoryItem(UserPrincipal principal, String executionId);

    void clearHistory(UserPrincipal principal);

    int pruneHistory(int retentionDays);
}

