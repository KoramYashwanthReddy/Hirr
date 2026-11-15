package com.hyrrapp.modules.support.experience.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.FeedbackResponseDto;
import com.hyrrapp.modules.support.experience.dto.SubmitFeedbackResponseRequest;
import com.hyrrapp.modules.support.experience.entity.*;
import com.hyrrapp.modules.support.experience.repository.*;
import com.hyrrapp.modules.support.experience.service.FeedbackCollectionService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackCollectionServiceImpl implements FeedbackCollectionService {

    private final FeedbackResponseRepository responseRepository;
    private final FeedbackQuestionResponseRepository questionResponseRepository;
    private final FeedbackInvitationRepository invitationRepository;
    private final SurveyRepository surveyRepository;
    private final SurveyQuestionRepository questionRepository;
    private final SupportTicketService ticketService;
    private final CustomerExperienceAuditEventRepository auditEventRepository;

    @Override
    @Transactional
    public FeedbackResponseDto submitFeedback(String ticketReference, SubmitFeedbackResponseRequest request, UserPrincipal principal) {
        TicketDto ticket = ticketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        // 1. Duplicate check: Response must not be silently overwritten
        if (responseRepository.existsByTicketReference(ticketReference)) {
            throw new IllegalStateException("Feedback response has already been submitted for ticket: " + ticketReference);
        }

        // 2. Resolve Invitation if present
        List<FeedbackInvitationEntity> invitations = invitationRepository.findByTicketReference(ticketReference);
        FeedbackInvitationEntity matchedInvitation = null;
        for (FeedbackInvitationEntity inv : invitations) {
            if (!"CANCELLED".equals(inv.getStatus()) && !"EXPIRED".equals(inv.getStatus())) {
                matchedInvitation = inv;
                break;
            }
        }

        // 3. Resolve Survey & Questions
        String surveyId = matchedInvitation != null ? matchedInvitation.getSurveyId() : "CXS-STANDARD-POST-RESOLUTION";
        int surveyVersion = matchedInvitation != null ? matchedInvitation.getSurveyVersion() : 1;

        SurveyEntity survey = surveyRepository.findBySurveyId(surveyId)
                .or(() -> surveyRepository.findByCode(surveyId))
                .orElseThrow(() -> new IllegalStateException("Survey definition not found for id: " + surveyId));

        List<SurveyQuestionEntity> questions = questionRepository.findBySurvey_SurveyIdOrderByDisplayOrderAsc(survey.getSurveyId());

        // 4. Validate Answers against Required Questions
        Map<String, SubmitFeedbackResponseRequest.QuestionAnswerInput> answerMap = new HashMap<>();
        if (request.getAnswers() != null) {
            for (var ans : request.getAnswers()) {
                answerMap.put(ans.getQuestionId(), ans);
            }
        }

        for (SurveyQuestionEntity q : questions) {
            if (Boolean.TRUE.equals(q.getRequiredFlag())) {
                if (!answerMap.containsKey(q.getQuestionId()) ||
                        answerMap.get(q.getQuestionId()).getAnswerValue() == null ||
                        answerMap.get(q.getQuestionId()).getAnswerValue().isBlank()) {
                    throw new IllegalStateException("Required survey question unanswered: " + q.getQuestionText() + " (" + q.getQuestionId() + ")");
                }
            }
        }

        // 5. Calculate CSAT and CES Scores
        Double rawCsat = null;
        Double normalizedCsat = null;
        Double rawCes = null;
        Double normalizedCes = null;
        String cesDirection = survey.getCesDirection();

        String responseId = "CXR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        FeedbackResponseEntity response = FeedbackResponseEntity.builder()
                .responseId(responseId)
                .invitationId(matchedInvitation != null ? matchedInvitation.getInvitationId() : null)
                .ticketReference(ticket.getPublicReference())
                .ticketId(ticket.getId())
                .customerId(ticket.getRequesterUserId())
                .customerEmail(ticket.getRequesterEmail())
                .customerName(ticket.getRequesterName())
                .companyId(ticket.getCompanyId())
                .companyName(ticket.getRequesterName())
                .surveyId(survey.getSurveyId())
                .surveyVersion(surveyVersion)
                .cesDirection(cesDirection)
                .generalComment(request.getGeneralComment())
                .channel(request.getChannel() != null ? request.getChannel().toUpperCase() : "PORTAL")
                .submittedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();

        List<FeedbackQuestionResponseEntity> qResponses = new ArrayList<>();

        for (SurveyQuestionEntity qDef : questions) {
            var answerInput = answerMap.get(qDef.getQuestionId());
            if (answerInput == null) continue;

            String val = answerInput.getAnswerValue();
            Double numericVal = answerInput.getNumericRating();
            if (numericVal == null && val != null) {
                try {
                    numericVal = Double.parseDouble(val);
                } catch (NumberFormatException ignored) {}
            }

            Double normalizedVal = null;
            if (numericVal != null && qDef.getScaleMax() > qDef.getScaleMin()) {
                double min = qDef.getScaleMin().doubleValue();
                double max = qDef.getScaleMax().doubleValue();
                double clamped = Math.max(min, Math.min(max, numericVal));

                if ("HIGHER_IS_MORE_EFFORT".equalsIgnoreCase(qDef.getScaleDirection())) {
                    // Invert: higher effort means lower satisfaction/ease
                    normalizedVal = ((max - clamped) / (max - min)) * 100.0;
                } else {
                    // Standard: higher is better/easier
                    normalizedVal = ((clamped - min) / (max - min)) * 100.0;
                }
                normalizedVal = BigDecimal.valueOf(normalizedVal).setScale(2, RoundingMode.HALF_UP).doubleValue();
            }

            if ("CSAT_RATING".equalsIgnoreCase(qDef.getQuestionType())) {
                rawCsat = numericVal;
                normalizedCsat = normalizedVal;
            } else if ("CUSTOMER_EFFORT_RATING".equalsIgnoreCase(qDef.getQuestionType())) {
                rawCes = numericVal;
                normalizedCes = normalizedVal;
            }

            FeedbackQuestionResponseEntity qResp = FeedbackQuestionResponseEntity.builder()
                    .response(response)
                    .questionId(qDef.getQuestionId())
                    .questionText(qDef.getQuestionText())
                    .questionType(qDef.getQuestionType())
                    .dimension(qDef.getDimension())
                    .answerValue(val)
                    .numericScore(numericVal)
                    .normalizedScore(normalizedVal)
                    .textComment(answerInput.getComment())
                    .createdAt(LocalDateTime.now())
                    .build();
            qResponses.add(qResp);
        }

        response.setRawCsatScore(rawCsat);
        response.setNormalizedCsatScore(normalizedCsat);
        response.setRawCesScore(rawCes);
        response.setNormalizedCesScore(normalizedCes);

        // Determine sentiment from normalized CSAT
        if (normalizedCsat != null) {
            if (normalizedCsat >= 75.0) response.setSentiment("POSITIVE");
            else if (normalizedCsat >= 50.0) response.setSentiment("NEUTRAL");
            else response.setSentiment("NEGATIVE");
        } else {
            response.setSentiment("NEUTRAL");
        }

        FeedbackResponseEntity saved = responseRepository.save(response);
        questionResponseRepository.saveAll(qResponses);
        saved.setQuestionResponses(qResponses);

        // 6. Update Invitation status to RESPONDED
        if (matchedInvitation != null) {
            matchedInvitation.setStatus("RESPONDED");
            matchedInvitation.setRespondedAt(LocalDateTime.now());
            matchedInvitation.setUpdatedAt(LocalDateTime.now());
            invitationRepository.save(matchedInvitation);
        }

        Long actorId = principal != null ? principal.getId() : ticket.getRequesterUserId();
        recordAudit("RESPONSE", responseId, "FEEDBACK_SUBMITTED", actorId, principal != null ? principal.getUsername() : ticket.getRequesterName(),
                "Submitted feedback for ticket " + ticketReference + " (CSAT=" + rawCsat + ", CES=" + rawCes + ")");
        log.info("Saved CX response {} for ticket {} with normalized CSAT {}% and CES {}%", responseId, ticketReference, normalizedCsat, normalizedCes);

        return toDto(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public FeedbackResponseDto getResponseByTicket(String ticketReference, UserPrincipal principal) {
        FeedbackResponseEntity entity = responseRepository.findByTicketReference(ticketReference)
                .orElse(null);
        if (entity == null) return null;
        return toDto(entity, true);
    }

    @Override
    @Transactional(readOnly = true)
    public FeedbackResponseDto getResponse(String responseId, UserPrincipal principal) {
        FeedbackResponseEntity entity = responseRepository.findByResponseId(responseId)
                .orElseThrow(() -> new IllegalArgumentException("Feedback response not found: " + responseId));
        return toDto(entity, true);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FeedbackResponseDto> searchResponses(String companyId, String surveyId, String sentiment, LocalDateTime start, LocalDateTime end, boolean includeComments, Pageable pageable) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        return responseRepository.searchResponses(companyId, surveyId, sentiment, s, e, pageable)
                .map(r -> toDto(r, includeComments));
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        CustomerExperienceAuditEventEntity event = CustomerExperienceAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("CUSTOMER")
                .detailsJson(details)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
    }

    private FeedbackResponseDto toDto(FeedbackResponseEntity entity, boolean includeComments) {
        List<FeedbackResponseDto.QuestionResponseDto> qDtos = entity.getQuestionResponses() != null
                ? entity.getQuestionResponses().stream().map(q -> FeedbackResponseDto.QuestionResponseDto.builder()
                        .questionId(q.getQuestionId())
                        .questionText(q.getQuestionText())
                        .questionType(q.getQuestionType())
                        .dimension(q.getDimension())
                        .answerValue(q.getAnswerValue())
                        .numericScore(q.getNumericScore())
                        .normalizedScore(q.getNormalizedScore())
                        .textComment(includeComments ? q.getTextComment() : null)
                        .build()).collect(Collectors.toList())
                : Collections.emptyList();

        return FeedbackResponseDto.builder()
                .responseId(entity.getResponseId())
                .invitationId(entity.getInvitationId())
                .ticketReference(entity.getTicketReference())
                .ticketId(entity.getTicketId())
                .customerId(entity.getCustomerId())
                .customerEmail(entity.getCustomerEmail())
                .customerName(entity.getCustomerName())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .surveyId(entity.getSurveyId())
                .surveyVersion(entity.getSurveyVersion())
                .rawCsatScore(entity.getRawCsatScore())
                .normalizedCsatScore(entity.getNormalizedCsatScore())
                .rawCesScore(entity.getRawCesScore())
                .normalizedCesScore(entity.getNormalizedCesScore())
                .cesDirection(entity.getCesDirection())
                .generalComment(includeComments ? entity.getGeneralComment() : null)
                .sentiment(entity.getSentiment())
                .channel(entity.getChannel())
                .submittedAt(entity.getSubmittedAt())
                .createdAt(entity.getCreatedAt())
                .questionResponses(qDtos)
                .build();
    }
}

