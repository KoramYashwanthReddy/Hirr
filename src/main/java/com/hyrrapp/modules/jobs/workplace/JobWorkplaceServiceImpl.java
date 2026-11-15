package com.hyrrapp.modules.jobs.workplace;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Production implementation of JobWorkplaceService for Module 17.
 */
@Slf4j
@Service
public class JobWorkplaceServiceImpl implements JobWorkplaceService {

    public static final String POLICY_VERSION = "v17.0-workplace-standard";

    @Override
    public JobWorkplaceArrangementDto resolveWorkplaceArrangement(JobPosting job) {
        if (job == null) {
            return JobWorkplaceArrangementDto.builder()
                    .employmentType(EmploymentType.FULL_TIME)
                    .employmentTypeDisplay("Full-time")
                    .workMode(WorkMode.ONSITE)
                    .workModeDisplay("On-site")
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        // 1. Employment Type
        EmploymentType empType = parseEmploymentType(job.getEmploymentType());
        String empTypeDisplay = formatEmploymentType(empType);

        // 2. Work Mode
        WorkMode workMode = parseWorkMode(job.getWorkMode(), job.getLocation(), job.getTitle());
        String workModeDisplay = formatWorkMode(workMode);

        // 3. Location Representation
        String rawLoc = job.getLocation() != null ? job.getLocation().trim() : "Remote / On-site";
        String city = null;
        String state = null;
        String country = null;

        // Parse comma-separated parts from location string if present (e.g. "Bangalore, Karnataka, India")
        if (rawLoc != null && rawLoc.contains(",")) {
            String[] parts = rawLoc.split(",");
            if (parts.length >= 3) {
                city = parts[0].trim();
                state = parts[1].trim();
                country = parts[2].trim();
            } else if (parts.length == 2) {
                city = parts[0].trim();
                country = parts[1].trim();
            }
        }

        String formattedLoc = rawLoc;

        String remoteEligibility = null;
        if (workMode == WorkMode.REMOTE) {
            String low = rawLoc.toLowerCase();
            if (low.contains("india")) {
                remoteEligibility = "India Only";
            } else if (low.contains("us") || low.contains("united states")) {
                remoteEligibility = "United States Only";
            } else {
                remoteEligibility = "Worldwide / Open";
            }
        }

        WorkplaceLocationDto locationDto = WorkplaceLocationDto.builder()
                .locationId(job.getLocationId())
                .rawLocation(rawLoc)
                .city(city)
                .state(state)
                .country(country)
                .remoteEligibility(remoteEligibility)
                .formattedDisplay(formattedLoc)
                .build();

        // 4. Working Conditions (Derive from existing attributes or safe defaults)
        WorkingConditionsDto conditionsDto = WorkingConditionsDto.builder()
                .workingHours(empType == EmploymentType.FULL_TIME ? "40 hrs / week" : (empType == EmploymentType.PART_TIME ? "20-30 hrs / week" : "Project-based"))
                .shiftArrangement("Standard day shift")
                .travelRequirement("Minimal to no travel")
                .onCallExpectation("Standard business hours")
                .hybridAttendance(workMode == WorkMode.HYBRID ? "2-3 days office attendance expected" : null)
                .contractDuration(empType == EmploymentType.CONTRACT ? "Fixed duration / renewable" : null)
                .build();

        return JobWorkplaceArrangementDto.builder()
                .jobId(job.getId())
                .employmentType(empType)
                .employmentTypeDisplay(empTypeDisplay)
                .workMode(workMode)
                .workModeDisplay(workModeDisplay)
                .location(locationDto)
                .workingConditions(conditionsDto)
                .policyVersion(POLICY_VERSION)
                .build();
    }

    @Override
    public void validateWorkplaceArrangement(String employmentType, String workMode, String location) {
        if (employmentType != null && !employmentType.isBlank()) {
            EmploymentType parsed = parseEmploymentType(employmentType);
            if (parsed == EmploymentType.OTHER && !employmentType.trim().equalsIgnoreCase("OTHER")) {
                throw new BadRequestException("Unsupported employment type: " + employmentType);
            }
        }

        if (workMode != null && !workMode.isBlank()) {
            String norm = workMode.trim().toUpperCase().replace("-", "_");
            if (!norm.contains("REMOTE") && !norm.contains("HYBRID") && !norm.contains("ONSITE") && !norm.contains("ON_SITE")) {
                throw new BadRequestException("Unsupported work mode: " + workMode);
            }
        }

        // Onsite jobs require a declared location
        if (workMode != null && (workMode.equalsIgnoreCase("ONSITE") || workMode.equalsIgnoreCase("ON_SITE"))) {
            if (location == null || location.isBlank()) {
                throw new BadRequestException("Onsite jobs require a specific physical workplace location");
            }
        }
    }

    private EmploymentType parseEmploymentType(String type) {
        if (type == null || type.isBlank()) {
            return EmploymentType.FULL_TIME;
        }
        String clean = type.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        try {
            return EmploymentType.valueOf(clean);
        } catch (IllegalArgumentException ex) {
            if (clean.contains("FULL")) return EmploymentType.FULL_TIME;
            if (clean.contains("PART")) return EmploymentType.PART_TIME;
            if (clean.contains("CONTRACT")) return EmploymentType.CONTRACT;
            if (clean.contains("TEMP")) return EmploymentType.TEMPORARY;
            if (clean.contains("INTERN")) return EmploymentType.INTERNSHIP;
            if (clean.contains("APPRENTICE")) return EmploymentType.APPRENTICESHIP;
            if (clean.contains("FREE")) return EmploymentType.FREELANCE;
            return EmploymentType.OTHER;
        }
    }

    private String formatEmploymentType(EmploymentType type) {
        return switch (type) {
            case FULL_TIME -> "Full-time";
            case PART_TIME -> "Part-time";
            case CONTRACT -> "Contract";
            case TEMPORARY -> "Temporary";
            case INTERNSHIP -> "Internship";
            case APPRENTICESHIP -> "Apprenticeship";
            case FREELANCE -> "Freelance";
            case OTHER -> "Other";
        };
    }

    private WorkMode parseWorkMode(String mode, String location, String title) {
        String combined = ((mode != null ? mode : "") + " " + (location != null ? location : "") + " " + (title != null ? title : "")).toLowerCase();
        if (combined.contains("remote")) {
            return WorkMode.REMOTE;
        }
        if (combined.contains("hybrid")) {
            return WorkMode.HYBRID;
        }
        return WorkMode.ONSITE;
    }

    private String formatWorkMode(WorkMode mode) {
        return switch (mode) {
            case ONSITE -> "On-site";
            case REMOTE -> "Remote";
            case HYBRID -> "Hybrid";
        };
    }
}

