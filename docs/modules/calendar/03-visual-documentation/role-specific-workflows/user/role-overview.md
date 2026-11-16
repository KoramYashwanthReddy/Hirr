# USER — calendar

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarSecurityController.java:L55 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'USER')")
