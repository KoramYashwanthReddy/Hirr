package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.SupportedTimezoneDto;
import com.hyrrapp.modules.calendar.dto.TimezoneConversionRequest;
import com.hyrrapp.modules.calendar.dto.TimezoneConversionResponse;
import com.hyrrapp.modules.calendar.dto.UpdateTimezoneRequest;
import com.hyrrapp.modules.calendar.dto.UserTimezoneDto;
import com.hyrrapp.modules.calendar.service.CalendarTimezoneService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/calendar/timezone", "/api/calendar/timezone"})
@RequiredArgsConstructor
public class CalendarTimezoneController {

    private final CalendarTimezoneService calendarTimezoneService;
    private final UserRepository userRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<UserTimezoneDto>> getUserTimezone(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = getUser(userDetails);
        UserTimezoneDto timezoneDto = calendarTimezoneService.getUserTimezone(user);
        return ResponseEntity.ok(ApiResponse.success("User timezone retrieved successfully", timezoneDto));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<UserTimezoneDto>> updateUserTimezone(
            @Valid @RequestBody UpdateTimezoneRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = getUser(userDetails);
        UserTimezoneDto timezoneDto = calendarTimezoneService.updateUserTimezone(user, request);
        return ResponseEntity.ok(ApiResponse.success("User timezone updated successfully", timezoneDto));
    }

    @GetMapping("/supported")
    public ResponseEntity<ApiResponse<List<SupportedTimezoneDto>>> getSupportedTimezones() {
        List<SupportedTimezoneDto> timezones = calendarTimezoneService.getSupportedTimezones();
        return ResponseEntity.ok(ApiResponse.success("Supported timezones retrieved successfully", timezones));
    }

    @PostMapping("/convert")
    public ResponseEntity<ApiResponse<TimezoneConversionResponse>> convertTimezone(
            @Valid @RequestBody TimezoneConversionRequest request
    ) {
        TimezoneConversionResponse response = calendarTimezoneService.convertTimezone(request);
        return ResponseEntity.ok(ApiResponse.success("Timezone conversion successful", response));
    }

    private User getUser(UserDetails userDetails) {
        if (userDetails == null || userDetails.getUsername() == null) {
            throw new ResourceNotFoundException("Authenticated user not found");
        }
        return userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + userDetails.getUsername()));
    }
}
