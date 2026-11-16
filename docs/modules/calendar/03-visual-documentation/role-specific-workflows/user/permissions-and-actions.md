# USER permission evidence in calendar

- src/main/java/com/hyrrapp/modules/calendar/controller/CalendarSecurityController.java:L55 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'USER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
