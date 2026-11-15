package com.hyrrapp.modules.support.experience.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.*;
import com.hyrrapp.modules.support.experience.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/experience")
@RequiredArgsConstructor
public class CustomerExperienceController {

    private final SurveyManagementService surveyService;
    private final FeedbackInvitationService invitationService;
    private final FeedbackCollectionService feedbackService;
    private final RepeatContactService repeatContactService;
    private final CustomerExperienceAnalyticsService analyticsService;
    private final CustomerExperienceDashboardService dashboardService;

    // -------------------------------------------------------------------------
    // 1. Dashboard Overview
    // -------------------------------------------------------------------------
    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurity.canViewCustomerExperienceDashboard()")
    public ResponseEntity<CustomerExperienceDashboardDto> getDashboard(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "period", defaultValue = "LAST_30_DAYS") String period,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(dashboardService.getDashboard(companyId, period, startDate, endDate));
    }

    // -------------------------------------------------------------------------
    // 2. Survey Management
    // -------------------------------------------------------------------------
    @GetMapping("/surveys")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<List<SurveyDto>> listSurveys() {
        return ResponseEntity.ok(surveyService.listSurveys());
    }

    @GetMapping("/surveys/{id}")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<SurveyDto> getSurvey(@PathVariable("id") String surveyId) {
        return ResponseEntity.ok(surveyService.getSurvey(surveyId));
    }

    @PostMapping("/surveys")
    @PreAuthorize("@supportSecurity.canManageFeedbackSurveys()")
    public ResponseEntity<SurveyDto> createSurvey(
            @Valid @RequestBody CreateSurveyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(surveyService.createSurvey(request, principal));
    }

    @PutMapping("/surveys/{id}")
    @PreAuthorize("@supportSecurity.canManageFeedbackSurveys()")
    public ResponseEntity<SurveyDto> updateSurvey(
            @PathVariable("id") String surveyId,
            @Valid @RequestBody UpdateSurveyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(surveyService.updateSurvey(surveyId, request, principal));
    }

    @PostMapping("/surveys/{id}/publish")
    @PreAuthorize("@supportSecurity.canManageFeedbackSurveys()")
    public ResponseEntity<SurveyDto> publishSurvey(
            @PathVariable("id") String surveyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(surveyService.publishSurvey(surveyId, principal));
    }

    @PostMapping("/surveys/{id}/retire")
    @PreAuthorize("@supportSecurity.canManageFeedbackSurveys()")
    public ResponseEntity<SurveyDto> retireSurvey(
            @PathVariable("id") String surveyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(surveyService.retireSurvey(surveyId, principal));
    }

    @GetMapping("/surveys/{id}/versions")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<List<SurveyVersionDto>> getSurveyVersions(@PathVariable("id") String surveyId) {
        return ResponseEntity.ok(surveyService.getSurveyVersions(surveyId));
    }

    // -------------------------------------------------------------------------
    // 3. Feedback Invitations
    // -------------------------------------------------------------------------
    @GetMapping("/invitations")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<Page<FeedbackInvitationDto>> searchInvitations(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "customerId", required = false) Long customerId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(invitationService.searchInvitations(status, companyId, customerId, pageable));
    }

    @GetMapping("/invitations/{id}")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<FeedbackInvitationDto> getInvitation(@PathVariable("id") String invitationId) {
        return ResponseEntity.ok(invitationService.getInvitation(invitationId));
    }

    @PostMapping("/invitations")
    @PreAuthorize("@supportSecurity.canManageFeedbackInvitations()")
    public ResponseEntity<FeedbackInvitationDto> createInvitation(
            @Valid @RequestBody CreateInvitationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(invitationService.createInvitation(request, principal));
    }

    @PostMapping("/invitations/{id}/cancel")
    @PreAuthorize("@supportSecurity.canManageFeedbackInvitations()")
    public ResponseEntity<FeedbackInvitationDto> cancelInvitation(
            @PathVariable("id") String invitationId,
            @RequestParam(name = "reason", required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(invitationService.cancelInvitation(invitationId, reason, principal));
    }

    // -------------------------------------------------------------------------
    // 4. Feedback Collection & Responses
    // -------------------------------------------------------------------------
    @PostMapping({"/feedback/{ticketRef}", "/responses/{ticketRef}"})
    @PreAuthorize("@supportSecurity.canSubmitFeedbackResponse()")
    public ResponseEntity<FeedbackResponseDto> submitFeedbackWithRef(
            @PathVariable("ticketRef") String ticketReference,
            @Valid @RequestBody SubmitFeedbackResponseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(feedbackService.submitFeedback(ticketReference, request, principal));
    }

    @PostMapping("/responses")
    @PreAuthorize("@supportSecurity.canSubmitFeedbackResponse()")
    public ResponseEntity<FeedbackResponseDto> submitFeedback(
            @Valid @RequestBody SubmitFeedbackResponseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String ref = request.getTicketReference();
        if (ref == null || ref.isBlank()) {
            throw new IllegalArgumentException("ticketReference is required for feedback submission");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(feedbackService.submitFeedback(ref, request, principal));
    }

    @GetMapping({"/feedback/{ticketRef}", "/responses/ticket/{ticketRef}"})
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<FeedbackResponseDto> getFeedbackForTicket(
            @PathVariable("ticketRef") String ticketReference,
            @AuthenticationPrincipal UserPrincipal principal) {
        FeedbackResponseDto dto = feedbackService.getResponseByTicket(ticketReference, principal);
        if (dto == null) return ResponseEntity.noContent().build();
        return ResponseEntity.ok(dto);
    }

    @GetMapping({"/feedback", "/responses"})
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<Page<FeedbackResponseDto>> searchResponses(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "surveyId", required = false) String surveyId,
            @RequestParam(name = "sentiment", required = false) String sentiment,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        boolean includeComments = principal != null &&
                principal.getAuthorities().stream().anyMatch(a ->
                        a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                        a.getAuthority().equals("ROLE_ADMIN") ||
                        a.getAuthority().equals("ROLE_SUPPORT_MANAGER") ||
                        a.getAuthority().equals("ROLE_CUSTOMER_SUCCESS_MANAGER") ||
                        a.getAuthority().equals("ROLE_SUPPORT_TEAM_LEAD"));

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(feedbackService.searchResponses(companyId, surveyId, sentiment, startDate, endDate, includeComments, pageable));
    }

    // -------------------------------------------------------------------------
    // 5. Repeat Contact Detection & Management
    // -------------------------------------------------------------------------
    @GetMapping("/repeat-contacts")
    @PreAuthorize("@supportSecurity.canManageRepeatContacts()")
    public ResponseEntity<Page<RepeatContactDto>> searchRepeatContacts(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "matchingMethod", required = false) String matchingMethod,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(repeatContactService.searchRepeatContacts(status, companyId, matchingMethod, startDate, endDate, pageable));
    }

    @GetMapping("/repeat-contacts/{id}")
    @PreAuthorize("@supportSecurity.canManageRepeatContacts()")
    public ResponseEntity<RepeatContactDto> getRepeatContact(@PathVariable("id") String repeatId) {
        return ResponseEntity.ok(repeatContactService.getRepeatContact(repeatId));
    }

    @PostMapping("/repeat-contacts/detect/{ticketRef}")
    @PreAuthorize("@supportSecurity.canManageRepeatContacts()")
    public ResponseEntity<RepeatContactDto> detectRepeatContact(@PathVariable("ticketRef") String ticketReference) {
        RepeatContactDto dto = repeatContactService.detectRepeatContact(ticketReference);
        if (dto == null) return ResponseEntity.noContent().build();
        return ResponseEntity.ok(dto);
    }

    @PostMapping("/repeat-contacts/{id}/correct")
    @PreAuthorize("@supportSecurity.canCorrectRepeatContactClassification()")
    public ResponseEntity<RepeatContactDto> correctRepeatContact(
            @PathVariable("id") String repeatId,
            @Valid @RequestBody CorrectRepeatContactRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(repeatContactService.correctClassification(repeatId, request, principal));
    }

    // -------------------------------------------------------------------------
    // 6. Analytics Endpoints
    // -------------------------------------------------------------------------
    @GetMapping("/analytics/csat")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<Double> getAverageCsat(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(analyticsService.calculateAverageCsat(companyId, startDate, endDate));
    }

    @GetMapping("/analytics/effort")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<CustomerEffortAnalyticsDto> getEffortAnalytics(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(analyticsService.getCustomerEffortAnalytics(companyId, startDate, endDate));
    }

    @GetMapping("/analytics/repeat-contacts")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<RepeatContactAnalyticsDto> getRepeatContactAnalytics(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(analyticsService.getRepeatContactAnalytics(companyId, startDate, endDate));
    }

    @GetMapping("/analytics/trends")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<List<SatisfactionTrendDto>> getTrends(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(name = "interval", defaultValue = "DAILY") String interval) {
        return ResponseEntity.ok(analyticsService.getTrends(companyId, startDate, endDate, interval));
    }

    @GetMapping("/analytics/categories")
    @PreAuthorize("@supportSecurity.canViewCustomerExperience()")
    public ResponseEntity<List<CategoryBreakdownDto>> getCategoryBreakdowns(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return ResponseEntity.ok(analyticsService.getCategoryBreakdowns(companyId, startDate, endDate));
    }
}

