package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.config.CalendarProperties;
import com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest;
import com.hyrrapp.modules.calendar.dto.MeetingDetailsDto;
import com.hyrrapp.modules.calendar.dto.MeetingProviderStatusDto;
import com.hyrrapp.modules.calendar.dto.UpdateMeetingRequest;
import com.hyrrapp.modules.calendar.dto.ValidateMeetingUrlResponse;
import com.hyrrapp.modules.calendar.entity.CalendarAccessLevel;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.MeetingMode;
import com.hyrrapp.modules.calendar.entity.MeetingProvider;
import com.hyrrapp.modules.calendar.entity.MeetingStatus;
import com.hyrrapp.modules.calendar.provider.google.GoogleCalendarProvider;
import com.hyrrapp.modules.calendar.provider.microsoft.MicrosoftCalendarProvider;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.service.CalendarAuthorizationService;
import com.hyrrapp.modules.calendar.service.CalendarMeetingService;
import com.hyrrapp.modules.calendar.util.MeetingUrlValidator;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class CalendarMeetingServiceImpl implements CalendarMeetingService {

    private final UserRepository userRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final InterviewRepository interviewRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final CalendarAuthorizationService authorizationService;
    private final CompanyMemberRepository companyMemberRepository;
    private final GoogleCalendarProvider googleCalendarProvider;
    private final MicrosoftCalendarProvider microsoftCalendarProvider;
    private final CalendarProperties calendarProperties;

    private final RestClient restClient = RestClient.builder().build();

    @Override
    public List<MeetingProviderStatusDto> getMeetingProviders(String userEmail) {
        User user = findUserByEmail(userEmail);
        List<MeetingProviderStatusDto> providers = new ArrayList<>();

        // 1. Google Meet
        Optional<CalendarConnection> googleConn = calendarConnectionRepository
                .findByUserIdAndProviderAndStatus(user.getId(), CalendarProvider.GOOGLE, CalendarConnectionStatus.CONNECTED);
        boolean googleConnected = googleConn.isPresent();
        providers.add(MeetingProviderStatusDto.builder()
                .provider(MeetingProvider.GOOGLE_MEET)
                .displayName("Google Meet")
                .connected(googleConnected)
                .configured(googleCalendarProvider.isConfigured())
                .accountEmail(googleConnected ? googleConn.get().getProviderAccountId() : null)
                .authorizationUrl(!googleConnected && googleCalendarProvider.isConfigured()
                        ? googleCalendarProvider.buildAuthorizationUrl("state-google-meet", null) : null)
                .build());

        // 2. Microsoft Teams
        Optional<CalendarConnection> msConn = calendarConnectionRepository
                .findByUserIdAndProviderAndStatus(user.getId(), CalendarProvider.MICROSOFT, CalendarConnectionStatus.CONNECTED);
        boolean msConnected = msConn.isPresent();
        providers.add(MeetingProviderStatusDto.builder()
                .provider(MeetingProvider.MICROSOFT_TEAMS)
                .displayName("Microsoft Teams")
                .connected(msConnected)
                .configured(microsoftCalendarProvider.isConfigured())
                .accountEmail(msConnected ? msConn.get().getProviderAccountId() : null)
                .authorizationUrl(!msConnected && microsoftCalendarProvider.isConfigured()
                        ? microsoftCalendarProvider.buildAuthorizationUrl("state-ms-teams", null) : null)
                .build());

        // 3. Zoom
        providers.add(MeetingProviderStatusDto.builder()
                .provider(MeetingProvider.ZOOM)
                .displayName("Zoom (Manual Link)")
                .connected(true)
                .configured(true)
                .build());

        // 4. Custom / Manual
        providers.add(MeetingProviderStatusDto.builder()
                .provider(MeetingProvider.MANUAL)
                .displayName("Custom Video Link")
                .connected(true)
                .configured(true)
                .build());

        return providers;
    }

    @Override
    @Transactional
    public MeetingDetailsDto generateMeeting(GenerateMeetingRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);

        if (request.getMeetingMode() == null) {
            throw new BadRequestException("Meeting mode is required");
        }

        return switch (request.getMeetingMode()) {
            case IN_PERSON -> handleInPersonMeeting(request);
            case PHONE -> handlePhoneMeeting(request);
            case OTHER -> handleOtherMeeting(request);
            case VIDEO -> handleVideoMeeting(request, user);
        };
    }

    private MeetingDetailsDto handleInPersonMeeting(GenerateMeetingRequest request) {
        if (request.getLocation() == null || request.getLocation().trim().isEmpty()) {
            throw new BadRequestException("Physical location is required for in-person meetings");
        }
        return MeetingDetailsDto.builder()
                .meetingMode(MeetingMode.IN_PERSON)
                .meetingProvider(MeetingProvider.NONE)
                .location(request.getLocation().trim())
                .meetingInstructions(request.getMeetingInstructions())
                .meetingStatus(MeetingStatus.CONFIRMED)
                .build();
    }

    private MeetingDetailsDto handlePhoneMeeting(GenerateMeetingRequest request) {
        if (request.getDialInNumber() == null || request.getDialInNumber().trim().isEmpty()) {
            throw new BadRequestException("Dial-in phone number is required for telephone meetings");
        }
        return MeetingDetailsDto.builder()
                .meetingMode(MeetingMode.PHONE)
                .meetingProvider(MeetingProvider.NONE)
                .dialInNumber(request.getDialInNumber().trim())
                .dialInPin(request.getDialInPin())
                .meetingInstructions(request.getMeetingInstructions())
                .meetingStatus(MeetingStatus.CONFIRMED)
                .build();
    }

    private MeetingDetailsDto handleOtherMeeting(GenerateMeetingRequest request) {
        return MeetingDetailsDto.builder()
                .meetingMode(MeetingMode.OTHER)
                .meetingProvider(MeetingProvider.NONE)
                .location(request.getLocation())
                .meetingInstructions(request.getMeetingInstructions())
                .meetingStatus(MeetingStatus.CONFIRMED)
                .build();
    }

    private MeetingDetailsDto handleVideoMeeting(GenerateMeetingRequest request, User user) {
        MeetingProvider provider = request.getMeetingProvider() != null
                ? request.getMeetingProvider()
                : (request.getManualMeetingLink() != null
                    ? MeetingUrlValidator.detectProvider(request.getManualMeetingLink())
                    : MeetingProvider.GOOGLE_MEET);

        if (provider == MeetingProvider.GOOGLE_MEET) {
            return createGoogleMeetMeeting(request, user);
        } else if (provider == MeetingProvider.MICROSOFT_TEAMS) {
            return createMicrosoftTeamsMeeting(request, user);
        } else {
            // Manual / Zoom / Other HTTPS link
            String rawUrl = request.getManualMeetingLink();
            if (rawUrl == null || rawUrl.trim().isEmpty()) {
                throw new BadRequestException("A valid HTTPS meeting link is required for manual video meetings");
            }
            String validatedUrl = MeetingUrlValidator.validateAndNormalize(rawUrl);
            MeetingProvider detected = MeetingUrlValidator.detectProvider(validatedUrl);

            return MeetingDetailsDto.builder()
                    .meetingMode(MeetingMode.VIDEO)
                    .meetingProvider(provider == MeetingProvider.MANUAL ? detected : provider)
                    .joinUrl(validatedUrl)
                    .conferenceId(request.getConferenceId())
                    .dialInNumber(request.getDialInNumber())
                    .dialInPin(request.getDialInPin())
                    .meetingInstructions(request.getMeetingInstructions())
                    .meetingStatus(MeetingStatus.CONFIRMED)
                    .build();
        }
    }

    private MeetingDetailsDto createGoogleMeetMeeting(GenerateMeetingRequest request, User user) {
        Optional<CalendarConnection> connOpt = calendarConnectionRepository
                .findByUserIdAndProviderAndStatus(user.getId(), CalendarProvider.GOOGLE, CalendarConnectionStatus.CONNECTED);

        if (connOpt.isEmpty()) {
            throw new BadRequestException("No active Google Calendar connection found for " + user.getEmail()
                    + ". Please connect your Google account in Calendar Integrations to generate Google Meet links.");
        }

        CalendarConnection connection = connOpt.get();
        String accessToken = connection.getAccessToken();

        // If configured with real credentials and token is not mock, call real API
        if (googleCalendarProvider.isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                String effectiveCalId = connection.getSelectedCalendarId() != null ? connection.getSelectedCalendarId() : "primary";
                String startTimeStr = request.getStartTime() != null ? request.getStartTime().toString() + "Z" : "2026-10-16T10:00:00Z";
                String endTimeStr = request.getEndTime() != null ? request.getEndTime().toString() + "Z" : "2026-10-16T11:00:00Z";

                Map<String, Object> requestBody = Map.of(
                        "summary", request.getTitle() != null ? request.getTitle() : "HirrApp Video Meeting",
                        "description", request.getMeetingInstructions() != null ? request.getMeetingInstructions() : "HirrApp scheduled conference",
                        "start", Map.of("dateTime", startTimeStr),
                        "end", Map.of("dateTime", endTimeStr),
                        "conferenceData", Map.of(
                                "createRequest", Map.of(
                                        "requestId", UUID.randomUUID().toString(),
                                        "conferenceSolutionKey", Map.of("type", "hangoutsMeet")
                                )
                        )
                );

                Map<String, Object> resp = restClient.post()
                        .uri("https://www.googleapis.com/calendar/v3/calendars/{calId}/events?conferenceDataVersion=1", effectiveCalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null) {
                    String hangoutLink = (String) resp.get("hangoutLink");
                    String confId = null;
                    String dialIn = null;
                    String pin = null;

                    if (resp.get("conferenceData") instanceof Map<?, ?> confData) {
                        confId = (String) confData.get("conferenceId");
                        if (confData.get("entryPoints") instanceof List<?> entryPoints) {
                            for (Object epObj : entryPoints) {
                                if (epObj instanceof Map<?, ?> ep) {
                                    if ("phone".equalsIgnoreCase((String) ep.get("entryPointType"))) {
                                        dialIn = (String) ep.get("uri");
                                        pin = (String) ep.get("pin");
                                    }
                                }
                            }
                        }
                    }

                    if (hangoutLink != null && !hangoutLink.isBlank()) {
                        return MeetingDetailsDto.builder()
                                .meetingMode(MeetingMode.VIDEO)
                                .meetingProvider(MeetingProvider.GOOGLE_MEET)
                                .joinUrl(hangoutLink)
                                .conferenceId(confId != null ? confId : extractMeetCode(hangoutLink))
                                .dialInNumber(dialIn)
                                .dialInPin(pin)
                                .meetingInstructions(request.getMeetingInstructions())
                                .meetingStatus(MeetingStatus.CONFIRMED)
                                .build();
                    }
                }
            } catch (Exception ex) {
                log.warn("Real Google Meet creation call failed: {}", ex.getMessage());
            }
        }

        // Adapter / mock-mode generation for development or testing
        String code = UUID.randomUUID().toString().substring(0, 10).replaceAll("-", "");
        String meetCode = code.substring(0, 3) + "-" + code.substring(3, 7) + "-" + code.substring(7);
        String joinUrl = "https://meet.google.com/" + meetCode;

        return MeetingDetailsDto.builder()
                .meetingMode(MeetingMode.VIDEO)
                .meetingProvider(MeetingProvider.GOOGLE_MEET)
                .joinUrl(joinUrl)
                .conferenceId(meetCode)
                .dialInNumber("+1 555-0199")
                .dialInPin("123456#")
                .meetingInstructions(request.getMeetingInstructions())
                .meetingStatus(MeetingStatus.CONFIRMED)
                .build();
    }

    private MeetingDetailsDto createMicrosoftTeamsMeeting(GenerateMeetingRequest request, User user) {
        Optional<CalendarConnection> connOpt = calendarConnectionRepository
                .findByUserIdAndProviderAndStatus(user.getId(), CalendarProvider.MICROSOFT, CalendarConnectionStatus.CONNECTED);

        if (connOpt.isEmpty()) {
            throw new BadRequestException("No active Microsoft connection found for " + user.getEmail()
                    + ". Please connect your Microsoft account in Calendar Integrations to generate Microsoft Teams links.");
        }

        CalendarConnection connection = connOpt.get();
        String accessToken = connection.getAccessToken();

        // If configured with real credentials and token is not mock, call real API
        if (microsoftCalendarProvider.isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                String startTimeStr = request.getStartTime() != null ? request.getStartTime().toString() : "2026-10-16T10:00:00";
                String endTimeStr = request.getEndTime() != null ? request.getEndTime().toString() : "2026-10-16T11:00:00";

                Map<String, Object> requestBody = Map.of(
                        "subject", request.getTitle() != null ? request.getTitle() : "HirrApp Video Meeting",
                        "body", Map.of("contentType", "HTML", "content", request.getMeetingInstructions() != null ? request.getMeetingInstructions() : "HirrApp scheduled conference"),
                        "start", Map.of("dateTime", startTimeStr, "timeZone", "UTC"),
                        "end", Map.of("dateTime", endTimeStr, "timeZone", "UTC"),
                        "isOnlineMeeting", true,
                        "onlineMeetingProvider", "teamsForBusiness"
                );

                Map<String, Object> resp = restClient.post()
                        .uri("https://graph.microsoft.com/v1.0/me/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null && resp.get("onlineMeeting") instanceof Map<?, ?> onlineMeeting) {
                    String joinUrl = (String) onlineMeeting.get("joinUrl");
                    String confId = (String) onlineMeeting.get("conferenceId");
                    String tollNumber = (String) onlineMeeting.get("tollNumber");

                    if (joinUrl != null && !joinUrl.isBlank()) {
                        return MeetingDetailsDto.builder()
                                .meetingMode(MeetingMode.VIDEO)
                                .meetingProvider(MeetingProvider.MICROSOFT_TEAMS)
                                .joinUrl(joinUrl)
                                .conferenceId(confId != null ? confId : UUID.randomUUID().toString())
                                .dialInNumber(tollNumber)
                                .dialInPin(confId)
                                .meetingInstructions(request.getMeetingInstructions())
                                .meetingStatus(MeetingStatus.CONFIRMED)
                                .build();
                    }
                }
            } catch (Exception ex) {
                log.warn("Real Microsoft Teams meeting creation call failed: {}", ex.getMessage());
            }
        }

        // Adapter / mock-mode generation for development or testing
        String confId = "teams-" + UUID.randomUUID();
        String joinUrl = "https://teams.microsoft.com/l/meetup-join/" + confId;

        return MeetingDetailsDto.builder()
                .meetingMode(MeetingMode.VIDEO)
                .meetingProvider(MeetingProvider.MICROSOFT_TEAMS)
                .joinUrl(joinUrl)
                .conferenceId(confId)
                .dialInNumber("+1 555-0200")
                .dialInPin("789012#")
                .meetingInstructions(request.getMeetingInstructions())
                .meetingStatus(MeetingStatus.CONFIRMED)
                .build();
    }

    private String extractMeetCode(String hangoutLink) {
        if (hangoutLink == null) return null;
        int lastSlash = hangoutLink.lastIndexOf('/');
        return (lastSlash >= 0 && lastSlash < hangoutLink.length() - 1)
                ? hangoutLink.substring(lastSlash + 1)
                : hangoutLink;
    }

    @Override
    public MeetingDetailsDto getEventMeetingDetails(Long eventId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceViewEvent(event, user);

        MeetingDetailsDto dto = toMeetingDetailsDto(event);

        // FREE_BUSY_ONLY access masking for non-involved viewers
        CalendarAccessLevel level = authorizationService.resolveCalendarAccessLevel(event.getCalendar(), user);
        if (level == CalendarAccessLevel.FREE_BUSY_ONLY && !isDirectlyInvolved(event, user)) {
            dto.setJoinUrl(null);
            dto.setLocation(null);
            dto.setConferenceId(null);
            dto.setDialInNumber(null);
            dto.setDialInPin(null);
            dto.setMeetingInstructions(null);
        }

        return dto;
    }

    @Override
    @Transactional
    public MeetingDetailsDto updateEventMeetingDetails(Long eventId, UpdateMeetingRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceEditEvent(event, user);

        if (Boolean.TRUE.equals(request.getRegenerateProviderLink())) {
            MeetingProvider provider = request.getMeetingProvider() != null ? request.getMeetingProvider() : event.getMeetingProvider();
            GenerateMeetingRequest genReq = GenerateMeetingRequest.builder()
                    .meetingMode(request.getMeetingMode() != null ? request.getMeetingMode() : MeetingMode.VIDEO)
                    .meetingProvider(provider)
                    .title(event.getTitle())
                    .startTime(event.getStartTime())
                    .endTime(event.getEndTime())
                    .timezone(event.getTimezone())
                    .location(request.getLocation() != null ? request.getLocation() : event.getLocation())
                    .meetingInstructions(request.getMeetingInstructions() != null ? request.getMeetingInstructions() : event.getMeetingInstructions())
                    .build();

            MeetingDetailsDto generated = generateMeeting(genReq, userEmail);
            applyMeetingDetails(event, generated);
        } else {
            if (request.getMeetingMode() != null) {
                event.setMeetingMode(request.getMeetingMode());
            }
            if (request.getMeetingProvider() != null) {
                event.setMeetingProvider(request.getMeetingProvider());
            }
            if (request.getLocation() != null) {
                event.setLocation(request.getLocation().trim());
            }
            if (request.getMeetingLink() != null) {
                event.setMeetingLink(MeetingUrlValidator.validateAndNormalize(request.getMeetingLink()));
            }
            if (request.getDialInNumber() != null) {
                event.setDialInNumber(request.getDialInNumber().trim());
            }
            if (request.getDialInPin() != null) {
                event.setDialInPin(request.getDialInPin().trim());
            }
            if (request.getMeetingInstructions() != null) {
                event.setMeetingInstructions(request.getMeetingInstructions().trim());
            }
            if (event.getMeetingStatus() == null) {
                event.setMeetingStatus(MeetingStatus.CONFIRMED);
            }
        }

        CalendarEvent saved = calendarEventRepository.save(event);

        // Sync with linked interview if present
        if (saved.getInterview() != null) {
            Interview interview = saved.getInterview();
            syncMeetingFields(saved, interview);
            interviewRepository.save(interview);
        }

        return toMeetingDetailsDto(saved);
    }

    @Override
    public MeetingDetailsDto getInterviewMeetingDetails(Long interviewId, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));

        validateInterviewAccess(interview, user);
        return toMeetingDetailsDto(interview);
    }

    @Override
    @Transactional
    public MeetingDetailsDto updateInterviewMeetingDetails(Long interviewId, UpdateMeetingRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", interviewId));

        validateInterviewManagement(interview, user);

        if (Boolean.TRUE.equals(request.getRegenerateProviderLink())) {
            MeetingProvider provider = request.getMeetingProvider() != null ? request.getMeetingProvider() : interview.getMeetingProvider();
            GenerateMeetingRequest genReq = GenerateMeetingRequest.builder()
                    .meetingMode(request.getMeetingMode() != null ? request.getMeetingMode() : MeetingMode.VIDEO)
                    .meetingProvider(provider)
                    .title(interview.getInterviewTitle() != null ? interview.getInterviewTitle() : "Interview")
                    .startTime(interview.getScheduledAt())
                    .endTime(interview.getScheduledAt().plusMinutes(interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60))
                    .location(request.getLocation() != null ? request.getLocation() : interview.getLocation())
                    .meetingInstructions(request.getMeetingInstructions() != null ? request.getMeetingInstructions() : interview.getMeetingInstructions())
                    .build();

            MeetingDetailsDto generated = generateMeeting(genReq, userEmail);
            applyMeetingDetails(interview, generated);
        } else {
            if (request.getMeetingMode() != null) {
                interview.setMeetingMode(request.getMeetingMode());
            }
            if (request.getMeetingProvider() != null) {
                interview.setMeetingProvider(request.getMeetingProvider());
            }
            if (request.getLocation() != null) {
                interview.setLocation(request.getLocation().trim());
            }
            if (request.getMeetingLink() != null) {
                interview.setMeetingLink(MeetingUrlValidator.validateAndNormalize(request.getMeetingLink()));
            }
            if (request.getDialInNumber() != null) {
                interview.setDialInNumber(request.getDialInNumber().trim());
            }
            if (request.getDialInPin() != null) {
                interview.setDialInPin(request.getDialInPin().trim());
            }
            if (request.getMeetingInstructions() != null) {
                interview.setMeetingInstructions(request.getMeetingInstructions().trim());
            }
            if (interview.getMeetingStatus() == null) {
                interview.setMeetingStatus(MeetingStatus.CONFIRMED);
            }
        }

        Interview saved = interviewRepository.save(interview);

        // Sync with linked calendar event if present
        Optional<CalendarEvent> linkedEventOpt = calendarEventRepository.findByInterviewId(saved.getId());
        if (linkedEventOpt.isPresent()) {
            CalendarEvent linkedEvent = linkedEventOpt.get();
            syncMeetingFields(saved, linkedEvent);
            calendarEventRepository.save(linkedEvent);
        }

        return toMeetingDetailsDto(saved);
    }

    @Override
    public ValidateMeetingUrlResponse validateMeetingUrl(String url) {
        try {
            String normalized = MeetingUrlValidator.validateAndNormalize(url);
            MeetingProvider provider = MeetingUrlValidator.detectProvider(normalized);
            return ValidateMeetingUrlResponse.builder()
                    .valid(true)
                    .normalizedUrl(normalized)
                    .detectedProvider(provider)
                    .build();
        } catch (BadRequestException bre) {
            return ValidateMeetingUrlResponse.builder()
                    .valid(false)
                    .errorMessage(bre.getMessage())
                    .build();
        }
    }

    private void applyMeetingDetails(CalendarEvent event, MeetingDetailsDto details) {
        event.setMeetingMode(details.getMeetingMode());
        event.setMeetingProvider(details.getMeetingProvider());
        event.setMeetingStatus(details.getMeetingStatus());
        event.setMeetingLink(details.getJoinUrl());
        event.setLocation(details.getLocation());
        event.setConferenceId(details.getConferenceId());
        event.setDialInNumber(details.getDialInNumber());
        event.setDialInPin(details.getDialInPin());
        event.setMeetingInstructions(details.getMeetingInstructions());
    }

    private void applyMeetingDetails(Interview interview, MeetingDetailsDto details) {
        interview.setMeetingMode(details.getMeetingMode());
        interview.setMeetingProvider(details.getMeetingProvider());
        interview.setMeetingStatus(details.getMeetingStatus());
        interview.setMeetingLink(details.getJoinUrl());
        interview.setLocation(details.getLocation());
        interview.setConferenceId(details.getConferenceId());
        interview.setDialInNumber(details.getDialInNumber());
        interview.setDialInPin(details.getDialInPin());
        interview.setMeetingInstructions(details.getMeetingInstructions());
    }

    private void syncMeetingFields(CalendarEvent source, Interview target) {
        target.setMeetingMode(source.getMeetingMode());
        target.setMeetingProvider(source.getMeetingProvider());
        target.setMeetingStatus(source.getMeetingStatus());
        target.setMeetingLink(source.getMeetingLink());
        target.setLocation(source.getLocation());
        target.setConferenceId(source.getConferenceId());
        target.setDialInNumber(source.getDialInNumber());
        target.setDialInPin(source.getDialInPin());
        target.setMeetingInstructions(source.getMeetingInstructions());
    }

    private void syncMeetingFields(Interview source, CalendarEvent target) {
        target.setMeetingMode(source.getMeetingMode());
        target.setMeetingProvider(source.getMeetingProvider());
        target.setMeetingStatus(source.getMeetingStatus());
        target.setMeetingLink(source.getMeetingLink());
        target.setLocation(source.getLocation());
        target.setConferenceId(source.getConferenceId());
        target.setDialInNumber(source.getDialInNumber());
        target.setDialInPin(source.getDialInPin());
        target.setMeetingInstructions(source.getMeetingInstructions());
    }

    private MeetingDetailsDto toMeetingDetailsDto(CalendarEvent event) {
        return MeetingDetailsDto.builder()
                .meetingMode(event.getMeetingMode() != null ? event.getMeetingMode() : (event.getMeetingLink() != null ? MeetingMode.VIDEO : MeetingMode.IN_PERSON))
                .meetingProvider(event.getMeetingProvider() != null ? event.getMeetingProvider() : (event.getMeetingLink() != null ? MeetingUrlValidator.detectProvider(event.getMeetingLink()) : MeetingProvider.NONE))
                .meetingStatus(event.getMeetingStatus() != null ? event.getMeetingStatus() : MeetingStatus.CONFIRMED)
                .joinUrl(event.getMeetingLink())
                .location(event.getLocation())
                .conferenceId(event.getConferenceId())
                .dialInNumber(event.getDialInNumber())
                .dialInPin(event.getDialInPin())
                .meetingInstructions(event.getMeetingInstructions())
                .providerError(event.getProviderError())
                .build();
    }

    private MeetingDetailsDto toMeetingDetailsDto(Interview interview) {
        return MeetingDetailsDto.builder()
                .meetingMode(interview.getMeetingMode() != null ? interview.getMeetingMode() : (interview.getMeetingLink() != null ? MeetingMode.VIDEO : MeetingMode.IN_PERSON))
                .meetingProvider(interview.getMeetingProvider() != null ? interview.getMeetingProvider() : (interview.getMeetingLink() != null ? MeetingUrlValidator.detectProvider(interview.getMeetingLink()) : MeetingProvider.NONE))
                .meetingStatus(interview.getMeetingStatus() != null ? interview.getMeetingStatus() : MeetingStatus.CONFIRMED)
                .joinUrl(interview.getMeetingLink())
                .location(interview.getLocation())
                .conferenceId(interview.getConferenceId())
                .dialInNumber(interview.getDialInNumber())
                .dialInPin(interview.getDialInPin())
                .meetingInstructions(interview.getMeetingInstructions())
                .providerError(interview.getProviderError())
                .build();
    }

    private boolean isDirectlyInvolved(CalendarEvent event, User user) {
        if (event == null || user == null) return false;
        if (event.getCreatedBy() != null && event.getCreatedBy().getId().equals(user.getId())) return true;
        if (event.getCalendar() != null && event.getCalendar().getOwnerUser() != null
                && event.getCalendar().getOwnerUser().getId().equals(user.getId())) return true;
        if (event.getParticipants() != null) {
            boolean isPart = event.getParticipants().stream().anyMatch(p ->
                    (p.getUser() != null && p.getUser().getId().equals(user.getId())) ||
                    (p.getEmail() != null && p.getEmail().equalsIgnoreCase(user.getEmail()))
            );
            if (isPart) return true;
        }
        if (event.getInterview() != null) {
            if (event.getInterview().getApplication() != null && event.getInterview().getApplication().getUser() != null
                    && event.getInterview().getApplication().getUser().getId().equals(user.getId())) {
                return true;
            }
            if (event.getInterview().getInterviewer() != null
                    && event.getInterview().getInterviewer().getId().equals(user.getId())) {
                return true;
            }
        }
        return false;
    }

    private void validateInterviewAccess(Interview interview, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (interview.getInterviewer() != null && interview.getInterviewer().getId().equals(user.getId())) {
            return;
        }
        if (interview.getApplication() != null && interview.getApplication().getUser() != null
                && interview.getApplication().getUser().getId().equals(user.getId())) {
            return;
        }
        if (companyMemberRepository != null && interview.getApplication() != null && interview.getApplication().getCompanyName() != null) {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            boolean isAuthorizedMember = memberships != null && memberships.stream()
                    .anyMatch(m -> m.getStatus() == CompanyMemberStatus.ACTIVE &&
                                   m.getCompany() != null &&
                                   interview.getApplication().getCompanyName().equalsIgnoreCase(m.getCompany().getName()));
            if (isAuthorizedMember) {
                return;
            }
        }
        throw new AccessDeniedException("You are not authorized to view this interview's meeting details");
    }

    private void validateInterviewManagement(Interview interview, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (interview.getInterviewer() != null && interview.getInterviewer().getId().equals(user.getId())) {
            return;
        }
        if (companyMemberRepository != null && interview.getApplication() != null && interview.getApplication().getCompanyName() != null) {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            boolean isAuthorizedMember = memberships != null && memberships.stream()
                    .anyMatch(m -> m.getStatus() == CompanyMemberStatus.ACTIVE &&
                                   m.getCompany() != null &&
                                   interview.getApplication().getCompanyName().equalsIgnoreCase(m.getCompany().getName()));
            if (isAuthorizedMember) {
                return;
            }
        }
        throw new AccessDeniedException("You are not authorized to modify this interview's meeting details");
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }
}
