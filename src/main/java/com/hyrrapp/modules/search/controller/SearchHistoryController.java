package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.history.dto.SearchHistoryDtos.*;
import com.hyrrapp.modules.search.history.service.SearchHistoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Slf4j
@RestController
@RequestMapping("/api/v1/search/history")
@RequiredArgsConstructor
public class SearchHistoryController {

    private final SearchHistoryService historyService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<SearchExecutionHistoryDto>>> getHistory(
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "executedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(dir, sortBy));

        Page<SearchExecutionHistoryDto> result = historyService.getHistory(
                principal,
                domain,
                status,
                query,
                from,
                to,
                pageRequest
        );
        return ResponseEntity.ok(ApiResponse.success("Search history retrieved successfully", result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SearchExecutionHistoryDto>> recordExecution(
            @Valid @RequestBody RecordSearchExecutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SearchExecutionHistoryDto result = historyService.recordExecution(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Search execution recorded", result));
    }

    @GetMapping("/{executionId}")
    public ResponseEntity<ApiResponse<SearchExecutionHistoryDto>> getHistoryDetails(
            @PathVariable("executionId") String executionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        SearchExecutionHistoryDto result = historyService.getHistoryDetails(principal, executionId);
        return ResponseEntity.ok(ApiResponse.success("Search history details retrieved", result));
    }

    @PostMapping("/{executionId}/re-execute")
    public ResponseEntity<ApiResponse<ReExecuteHistoryResponse>> reExecute(
            @PathVariable("executionId") String executionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        ReExecuteHistoryResponse result = historyService.reExecute(
                principal,
                executionId,
                PageRequest.of(page, size)
        );
        return ResponseEntity.ok(ApiResponse.success("Search re-executed successfully", result));
    }

    @DeleteMapping("/{executionId}")
    public ResponseEntity<ApiResponse<Void>> deleteHistoryItem(
            @PathVariable("executionId") String executionId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        historyService.deleteHistoryItem(principal, executionId);
        return ResponseEntity.ok(ApiResponse.success("History item deleted successfully", null));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> clearHistory(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        historyService.clearHistory(principal);
        return ResponseEntity.ok(ApiResponse.success("Search history cleared successfully", null));
    }

    @PostMapping("/prune")
    public ResponseEntity<ApiResponse<Integer>> pruneHistory(
            @RequestParam(defaultValue = "90") int retentionDays
    ) {
        int pruned = historyService.pruneHistory(retentionDays);
        return ResponseEntity.ok(ApiResponse.success("History retention policy executed", pruned));
    }
}

