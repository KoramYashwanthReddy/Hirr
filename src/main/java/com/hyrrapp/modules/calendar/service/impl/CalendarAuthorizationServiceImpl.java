package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.calendar.dto.CreateCalendarRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarPermissionRepository;
import com.hyrrapp.modules.calendar.service.CalendarAuthorizationService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarAuthorizationServiceImpl implements CalendarAuthorizationService {

    private final CompanyMemberRepository companyMemberRepository;
    private final CalendarPermissionRepository calendarPermissionRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final CalendarSecurityAuditService auditService;

    @Override
    public boolean canViewCalendar(Calendar calendar, User user) {
        if (calendar == null || user == null) {
            return false;
        }

        // SYSTEM Calendars: readable by any authenticated user
        if (calendar.getScope() == CalendarScope.SYSTEM) {
            return true;
        }

        // PERSONAL Calendars:
        // Strictly private to the owner unless explicitly shared.
        // Even SUPER_ADMIN/ADMIN cannot view another user's personal calendar without explicit permission.
        if (calendar.getScope() == CalendarScope.PERSONAL) {
            if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId())) {
                return true;
            }
            return hasDirectPermission(calendar.getId(), user.getId(), CalendarAccessLevel.FREE_BUSY_ONLY);
        }

        // ORGANIZATION Calendars:
        // Must be an active member of the company that owns the calendar.
        // Tenant boundary strictly enforced; cross-tenant access is denied.
        if (calendar.getScope() == CalendarScope.ORGANIZATION) {
            if (calendar.getCompany() == null) {
                return false;
            }
            Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                    user.getId(), calendar.getCompany().getId()
            );
            if (membership.isPresent() && membership.get().getStatus() == CompanyMemberStatus.ACTIVE) {
                return true;
            }
            return hasDirectPermission(calendar.getId(), user.getId(), CalendarAccessLevel.FREE_BUSY_ONLY);
        }

        // SHARED Calendars:
        // Must be the owner or have explicit granted permission
        if (calendar.getScope() == CalendarScope.SHARED) {
            if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId())) {
                return true;
            }
            return hasDirectPermission(calendar.getId(), user.getId(), CalendarAccessLevel.FREE_BUSY_ONLY);
        }

        return false;
    }

    @Override
    public boolean canCreateCalendar(CreateCalendarRequest request, User user) {
        if (request == null || user == null) {
            return false;
        }

        CalendarScope scope = request.getScope() != null ? request.getScope() : CalendarScope.PERSONAL;

        if (scope == CalendarScope.SYSTEM) {
            return isPlatformAdmin(user);
        }

        if (scope == CalendarScope.PERSONAL || scope == CalendarScope.SHARED) {
            return true;
        }

        if (scope == CalendarScope.ORGANIZATION) {
            if (request.getCompanyId() == null) {
                return false;
            }
            Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                    user.getId(), request.getCompanyId()
            );
            if (membership.isEmpty() || membership.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                return false;
            }
            CompanyRole role = membership.get().getRole();
            return role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN;
        }

        return false;
    }

    @Override
    public boolean canEditCalendar(Calendar calendar, User user) {
        if (calendar == null || user == null) {
            return false;
        }

        if (calendar.getScope() == CalendarScope.SYSTEM) {
            return isPlatformAdmin(user);
        }

        if (calendar.getScope() == CalendarScope.PERSONAL) {
            return calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId());
        }

        if (calendar.getScope() == CalendarScope.ORGANIZATION) {
            if (calendar.getCompany() == null) {
                return false;
            }
            Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                    user.getId(), calendar.getCompany().getId()
            );
            if (membership.isEmpty() || membership.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                return false;
            }
            CompanyRole role = membership.get().getRole();
            return role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN;
        }

        if (calendar.getScope() == CalendarScope.SHARED) {
            if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId())) {
                return true;
            }
            return hasDirectPermission(calendar.getId(), user.getId(), CalendarAccessLevel.ADMIN);
        }

        return false;
    }

    @Override
    public boolean canDeleteCalendar(Calendar calendar, User user) {
        if (calendar == null || user == null) {
            return false;
        }

        // Primary calendars cannot be deleted
        if (calendar.isPrimary()) {
            return false;
        }

        if (calendar.getScope() == CalendarScope.SYSTEM) {
            return user.getRole() == Role.SUPER_ADMIN;
        }

        return canEditCalendar(calendar, user);
    }

    @Override
    public boolean canCreateEvent(Calendar calendar, User user) {
        if (calendar == null || user == null) {
            return false;
        }

        if (calendar.getScope() == CalendarScope.SYSTEM) {
            return isPlatformAdmin(user);
        }

        if (calendar.getScope() == CalendarScope.PERSONAL) {
            if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId())) {
                return true;
            }
            return hasDirectPermission(calendar.getId(), user.getId(), CalendarAccessLevel.READ_WRITE);
        }

        if (calendar.getScope() == CalendarScope.ORGANIZATION) {
            if (calendar.getCompany() == null) {
                return false;
            }
            Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                    user.getId(), calendar.getCompany().getId()
            );
            if (membership.isEmpty() || membership.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                return false;
            }
            CompanyRole role = membership.get().getRole();
            return role == CompanyRole.COMPANY_OWNER ||
                   role == CompanyRole.COMPANY_ADMIN ||
                   role == CompanyRole.RECRUITER ||
                   role == CompanyRole.HIRING_MANAGER;
        }

        if (calendar.getScope() == CalendarScope.SHARED) {
            if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId())) {
                return true;
            }
            return hasDirectPermission(calendar.getId(), user.getId(), CalendarAccessLevel.READ_WRITE);
        }

        return false;
    }

    @Override
    public boolean canViewEvent(CalendarEvent event, User user) {
        if (event == null || user == null) {
            return false;
        }

        // Creator can always view their own event
        if (event.getCreatedBy() != null && event.getCreatedBy().getId().equals(user.getId())) {
            return true;
        }

        // Direct participant can view
        if (calendarParticipantRepository.findByEventIdAndUserId(event.getId(), user.getId()).isPresent()) {
            return true;
        }
        if (user.getEmail() != null && calendarParticipantRepository.findByEventIdAndEmail(event.getId(), user.getEmail().toLowerCase()).isPresent()) {
            return true;
        }

        // Interview-linked event access
        if (event.getInterview() != null) {
            // 1. Candidate applicant
            if (event.getInterview().getApplication() != null &&
                event.getInterview().getApplication().getUser() != null &&
                event.getInterview().getApplication().getUser().getId().equals(user.getId())) {
                return true;
            }
            // 2. Assigned interviewer
            if (event.getInterview().getInterviewer() != null &&
                event.getInterview().getInterviewer().getId().equals(user.getId())) {
                return true;
            }
            // 3. Organization recruitment team for the job
            if (event.getCalendar() != null && event.getCalendar().getCompany() != null) {
                Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                        user.getId(), event.getCalendar().getCompany().getId()
                );
                if (membership.isPresent() && membership.get().getStatus() == CompanyMemberStatus.ACTIVE) {
                    CompanyRole cRole = membership.get().getRole();
                    if (cRole == CompanyRole.COMPANY_OWNER || cRole == CompanyRole.COMPANY_ADMIN ||
                        cRole == CompanyRole.RECRUITER || cRole == CompanyRole.HIRING_MANAGER) {
                        return true;
                    }
                }
            }
        }

        // Parent calendar visibility
        return canViewCalendar(event.getCalendar(), user);
    }

    @Override
    public boolean canEditEvent(CalendarEvent event, User user) {
        if (event == null || user == null) {
            return false;
        }

        if (event.getCalendar() != null && event.getCalendar().getScope() == CalendarScope.SYSTEM) {
            return isPlatformAdmin(user);
        }

        // Creator has edit rights
        if (event.getCreatedBy() != null && event.getCreatedBy().getId().equals(user.getId())) {
            return true;
        }

        // Organization calendar manager
        if (event.getCalendar() != null && event.getCalendar().getScope() == CalendarScope.ORGANIZATION) {
            if (event.getCalendar().getCompany() == null) return false;
            Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                    user.getId(), event.getCalendar().getCompany().getId()
            );
            if (membership.isPresent() && membership.get().getStatus() == CompanyMemberStatus.ACTIVE) {
                CompanyRole r = membership.get().getRole();
                return r == CompanyRole.COMPANY_OWNER || r == CompanyRole.COMPANY_ADMIN || r == CompanyRole.RECRUITER;
            }
        }

        // Personal / shared calendar owner or write access
        return canCreateEvent(event.getCalendar(), user);
    }

    @Override
    public boolean canDeleteEvent(CalendarEvent event, User user) {
        return canEditEvent(event, user);
    }

    @Override
    public boolean canManagePermissions(Calendar calendar, User user) {
        if (calendar == null || user == null) {
            return false;
        }

        if (calendar.getScope() == CalendarScope.SYSTEM) {
            return isPlatformAdmin(user);
        }

        if (calendar.getScope() == CalendarScope.PERSONAL || calendar.getScope() == CalendarScope.SHARED) {
            return calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId());
        }

        if (calendar.getScope() == CalendarScope.ORGANIZATION) {
            if (calendar.getCompany() == null) return false;
            Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                    user.getId(), calendar.getCompany().getId()
            );
            if (membership.isEmpty() || membership.get().getStatus() != CompanyMemberStatus.ACTIVE) {
                return false;
            }
            CompanyRole role = membership.get().getRole();
            return role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN;
        }

        return false;
    }

    @Override
    public CalendarAccessLevel resolveCalendarAccessLevel(Calendar calendar, User user) {
        if (calendar == null || user == null) {
            return null;
        }

        if (calendar.getScope() == CalendarScope.SYSTEM) {
            return isPlatformAdmin(user) ? CalendarAccessLevel.ADMIN : CalendarAccessLevel.READ_ONLY;
        }

        if (calendar.getScope() == CalendarScope.PERSONAL) {
            if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId())) {
                return CalendarAccessLevel.ADMIN;
            }
            return getDirectPermissionLevel(calendar.getId(), user.getId());
        }

        if (calendar.getScope() == CalendarScope.ORGANIZATION && calendar.getCompany() != null) {
            Optional<CompanyMember> membership = companyMemberRepository.findByUserIdAndCompanyId(
                    user.getId(), calendar.getCompany().getId()
            );
            if (membership.isPresent() && membership.get().getStatus() == CompanyMemberStatus.ACTIVE) {
                CompanyRole role = membership.get().getRole();
                if (role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN) {
                    return CalendarAccessLevel.ADMIN;
                }
                if (role == CompanyRole.RECRUITER || role == CompanyRole.HIRING_MANAGER) {
                    return CalendarAccessLevel.READ_WRITE;
                }
                if (role == CompanyRole.INTERVIEWER) {
                    return CalendarAccessLevel.READ_ONLY;
                }
            }
            return getDirectPermissionLevel(calendar.getId(), user.getId());
        }

        if (calendar.getScope() == CalendarScope.SHARED) {
            if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(user.getId())) {
                return CalendarAccessLevel.ADMIN;
            }
            return getDirectPermissionLevel(calendar.getId(), user.getId());
        }

        return null;
    }

    @Override
    public void enforceViewCalendar(Calendar calendar, User user) {
        if (!canViewCalendar(calendar, user)) {
            String idStr = calendar != null ? String.valueOf(calendar.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "VIEW_CALENDAR", "CALENDAR", idStr, "Not authorized to view calendar");
            throw new UnauthorizedException("Unauthorized: You do not have permission to view calendar ID " + idStr);
        }
    }

    @Override
    public void enforceCreateCalendar(CreateCalendarRequest request, User user) {
        if (!canCreateCalendar(request, user)) {
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "CREATE_CALENDAR", "CALENDAR", "N/A", "Not authorized to create calendar with requested scope/company");
            throw new UnauthorizedException("Unauthorized: You do not have permission to create this calendar");
        }
    }

    @Override
    public void enforceEditCalendar(Calendar calendar, User user) {
        if (!canEditCalendar(calendar, user)) {
            String idStr = calendar != null ? String.valueOf(calendar.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "EDIT_CALENDAR", "CALENDAR", idStr, "Not authorized to edit calendar");
            throw new UnauthorizedException("Unauthorized: You do not have permission to edit calendar ID " + idStr);
        }
    }

    @Override
    public void enforceDeleteCalendar(Calendar calendar, User user) {
        if (!canDeleteCalendar(calendar, user)) {
            String idStr = calendar != null ? String.valueOf(calendar.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "DELETE_CALENDAR", "CALENDAR", idStr, "Not authorized to delete calendar");
            throw new UnauthorizedException("Unauthorized: You do not have permission to delete calendar ID " + idStr);
        }
    }

    @Override
    public void enforceCreateEvent(Calendar calendar, User user) {
        if (!canCreateEvent(calendar, user)) {
            String idStr = calendar != null ? String.valueOf(calendar.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "CREATE_EVENT", "CALENDAR", idStr, "Not authorized to create event on calendar");
            throw new UnauthorizedException("Unauthorized: You do not have permission to create events on calendar ID " + idStr);
        }
    }

    @Override
    public void enforceViewEvent(CalendarEvent event, User user) {
        if (!canViewEvent(event, user)) {
            String idStr = event != null ? String.valueOf(event.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "VIEW_EVENT", "CALENDAR_EVENT", idStr, "Not authorized to view event");
            throw new UnauthorizedException("Unauthorized: You do not have permission to view event ID " + idStr);
        }
    }

    @Override
    public void enforceEditEvent(CalendarEvent event, User user) {
        if (!canEditEvent(event, user)) {
            String idStr = event != null ? String.valueOf(event.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "EDIT_EVENT", "CALENDAR_EVENT", idStr, "Not authorized to edit event");
            throw new UnauthorizedException("Unauthorized: You do not have permission to modify event ID " + idStr);
        }
    }

    @Override
    public void enforceDeleteEvent(CalendarEvent event, User user) {
        if (!canDeleteEvent(event, user)) {
            String idStr = event != null ? String.valueOf(event.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "DELETE_EVENT", "CALENDAR_EVENT", idStr, "Not authorized to delete event");
            throw new UnauthorizedException("Unauthorized: You do not have permission to delete event ID " + idStr);
        }
    }

    @Override
    public void enforceManagePermissions(Calendar calendar, User user) {
        if (!canManagePermissions(calendar, user)) {
            String idStr = calendar != null ? String.valueOf(calendar.getId()) : "null";
            auditService.recordAccessDenied(user != null ? user.getEmail() : "anonymous",
                    user != null ? user.getRole().name() : "NONE",
                    "MANAGE_PERMISSIONS", "CALENDAR", idStr, "Not authorized to manage permissions on calendar");
            throw new UnauthorizedException("Unauthorized: You do not have permission to manage permissions on calendar ID " + idStr);
        }
    }

    @Override
    public void validateEventBelongsToCalendar(CalendarEvent event, Long calendarId) {
        if (event == null || calendarId == null) {
            throw new BadRequestException("Event and calendar identifier are required");
        }
        if (event.getCalendar() == null || !calendarId.equals(event.getCalendar().getId())) {
            auditService.recordSecurityViolation(
                    "SYSTEM",
                    "EVENT_CALENDAR_MISMATCH",
                    "CALENDAR_EVENT",
                    String.valueOf(event.getId()),
                    String.format("Event %d belongs to calendar %s, but request referenced calendar %d",
                            event.getId(),
                            event.getCalendar() != null ? event.getCalendar().getId() : "null",
                            calendarId)
            );
            throw new BadRequestException("Event ID " + event.getId() + " does not belong to calendar ID " + calendarId);
        }
    }

    private boolean isPlatformAdmin(User user) {
        return user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN;
    }

    private boolean hasDirectPermission(Long calendarId, Long userId, CalendarAccessLevel minimumLevel) {
        Optional<CalendarPermission> perm = calendarPermissionRepository.findByCalendarIdAndGranteeUserId(calendarId, userId);
        if (perm.isEmpty()) {
            return false;
        }
        CalendarAccessLevel userLevel = perm.get().getPermissionLevel();
        return isLevelAtLeast(userLevel, minimumLevel);
    }

    private CalendarAccessLevel getDirectPermissionLevel(Long calendarId, Long userId) {
        return calendarPermissionRepository.findByCalendarIdAndGranteeUserId(calendarId, userId)
                .map(CalendarPermission::getPermissionLevel)
                .orElse(null);
    }

    private boolean isLevelAtLeast(CalendarAccessLevel current, CalendarAccessLevel minimum) {
        if (current == null || minimum == null) return false;
        if (current == CalendarAccessLevel.ADMIN) return true;
        if (current == CalendarAccessLevel.READ_WRITE) {
            return minimum != CalendarAccessLevel.ADMIN;
        }
        if (current == CalendarAccessLevel.READ_ONLY) {
            return minimum == CalendarAccessLevel.READ_ONLY || minimum == CalendarAccessLevel.FREE_BUSY_ONLY;
        }
        if (current == CalendarAccessLevel.FREE_BUSY_ONLY) {
            return minimum == CalendarAccessLevel.FREE_BUSY_ONLY;
        }
        return false;
    }
}
