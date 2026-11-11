package com.hyrrapp.modules.search.service.impl;

import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.search.dto.GlobalSearchCategoryGroupDto;
import com.hyrrapp.modules.search.dto.GlobalSearchResultDto;
import com.hyrrapp.modules.search.dto.GlobalSearchResponse;
import com.hyrrapp.modules.search.service.GlobalSearchService;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GlobalSearchServiceImpl implements GlobalSearchService {

    private final UserRepository userRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final CompanyRepository companyRepository;
    private final SuperAdminAuditLogRepository auditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.SubscriptionRepository subscriptionRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository planRepository;

    private static final List<NavigationItem> SYSTEM_NAV_ITEMS = List.of(
            new NavigationItem("Dashboard", "Overview metrics, active statistics, executive alerts", "dashboard", "home"),
            new NavigationItem("User Management", "Manage system users, recruiters, company owners & governance", "users", "user"),
            new NavigationItem("Company Management", "Enterprise company directory, verification & approvals", "companies", "building"),
            new NavigationItem("Applications Audit", "Candidate job application pipeline, stage tracking & resumes", "applications", "file-text"),
            new NavigationItem("Interviews Audit", "Scheduled interview sessions, scorecards & feedback", "interviews", "calendar"),
            new NavigationItem("Automation Engine", "Automated workflow rules, email triggers & background actions", "automations", "zap"),
            new NavigationItem("Reports & Analytics", "Executive recruitment reports, funnel metrics & exports", "reports", "bar-chart"),
            new NavigationItem("Billing & Subscriptions", "Enterprise plans, subscription invoices & payment methods", "billing", "credit-card"),
            new NavigationItem("Roles & Permissions", "Access control matrix, admin privileges & role definitions", "roles-permissions", "shield"),
            new NavigationItem("Feature Management", "Platform feature flags, experimental toggles & rollouts", "features", "toggle-right"),
            new NavigationItem("System Health", "Database diagnostics, server performance & cluster status", "system-health", "cpu"),
            new NavigationItem("Security Center", "Security logs, active login devices, password policies", "security", "lock"),
            new NavigationItem("Custom Settings", "Global system configuration, white-label branding & timeouts", "settings", "sliders"),
            new NavigationItem("Audit Logs", "System audit trails, admin action logs & compliance export", "audit-logs", "list"),
            new NavigationItem("API Documentation", "REST API reference, endpoint schemas & developer webhooks", "api-docs", "code"),
            new NavigationItem("Integrations", "Connect Slack, Zoom, Workday, Salesforce & third-party tools", "integrations", "grid"),
            new NavigationItem("Support & Feedback", "Help desk tickets, support inquiries & user feedback", "support", "help-circle"),
            new NavigationItem("Communications", "System announcements, user notifications & email templates", "communications", "message-square"),
            new NavigationItem("Admin Profile", "Account credentials, personal details & active sessions", "profile", "user-check")
    );

    private record NavigationItem(String title, String subtitle, String targetView, String icon) {}

    @Override
    public GlobalSearchResponse searchGlobal(String query, String categoryFilter, int limitPerCategory) {
        String q = (query != null) ? query.trim().toLowerCase() : "";
        String cat = (categoryFilter != null && !categoryFilter.isBlank()) ? categoryFilter.toUpperCase() : "ALL";
        int limit = (limitPerCategory > 0) ? Math.min(limitPerCategory, 100) : 50;

        List<GlobalSearchCategoryGroupDto> categoryGroups = new ArrayList<>();
        int totalCount = 0;

        // 1. Search Users
        if ("ALL".equals(cat) || "USERS".equals(cat)) {
            List<GlobalSearchResultDto> userResults = searchUsers(q, limit);
            if (!userResults.isEmpty()) {
                categoryGroups.add(GlobalSearchCategoryGroupDto.builder()
                        .category("USERS")
                        .label("Users & Administrators")
                        .count(userResults.size())
                        .items(userResults)
                        .build());
                totalCount += userResults.size();
            }
        }

        // 2. Search Applications
        if ("ALL".equals(cat) || "APPLICATIONS".equals(cat)) {
            List<GlobalSearchResultDto> appResults = searchApplications(q, limit);
            if (!appResults.isEmpty()) {
                categoryGroups.add(GlobalSearchCategoryGroupDto.builder()
                        .category("APPLICATIONS")
                        .label("Candidate Applications")
                        .count(appResults.size())
                        .items(appResults)
                        .build());
                totalCount += appResults.size();
            }
        }

        // 3. Search Interviews
        if ("ALL".equals(cat) || "INTERVIEWS".equals(cat)) {
            List<GlobalSearchResultDto> intResults = searchInterviews(q, limit);
            if (!intResults.isEmpty()) {
                categoryGroups.add(GlobalSearchCategoryGroupDto.builder()
                        .category("INTERVIEWS")
                        .label("Interview Sessions")
                        .count(intResults.size())
                        .items(intResults)
                        .build());
                totalCount += intResults.size();
            }
        }

        // 4. Search Companies
        if ("ALL".equals(cat) || "COMPANIES".equals(cat)) {
            List<GlobalSearchResultDto> compResults = searchCompanies(q, limit);
            if (!compResults.isEmpty()) {
                categoryGroups.add(GlobalSearchCategoryGroupDto.builder()
                        .category("COMPANIES")
                        .label("Companies & Enterprise Tenants")
                        .count(compResults.size())
                        .items(compResults)
                        .build());
                totalCount += compResults.size();
            }
        }

        // 5. Search System Audit Logs
        if ("ALL".equals(cat) || "LOGS".equals(cat) || "AUDIT_LOGS".equals(cat)) {
            List<GlobalSearchResultDto> logResults = searchAuditLogs(q, limit);
            if (!logResults.isEmpty()) {
                categoryGroups.add(GlobalSearchCategoryGroupDto.builder()
                        .category("LOGS")
                        .label("System Audit Logs")
                        .count(logResults.size())
                        .items(logResults)
                        .build());
                totalCount += logResults.size();
            }
        }

        // 6. Search Subscriptions & Invoices
        if ("ALL".equals(cat) || "BILLING".equals(cat) || "SUBSCRIPTIONS".equals(cat)) {
            List<GlobalSearchResultDto> billResults = searchBilling(q, limit);
            if (!billResults.isEmpty()) {
                categoryGroups.add(GlobalSearchCategoryGroupDto.builder()
                        .category("BILLING")
                        .label("Subscriptions & Billing")
                        .count(billResults.size())
                        .items(billResults)
                        .build());
                totalCount += billResults.size();
            }
        }

        // 7. Search System Navigation & Views
        if ("ALL".equals(cat) || "SETTINGS".equals(cat) || "NAVIGATION".equals(cat) || "PAGES".equals(cat)) {
            List<GlobalSearchResultDto> navResults = searchNavigation(q, limit);
            if (!navResults.isEmpty()) {
                categoryGroups.add(GlobalSearchCategoryGroupDto.builder()
                        .category("NAVIGATION")
                        .label("System Navigation & Views")
                        .count(navResults.size())
                        .items(navResults)
                        .build());
                totalCount += navResults.size();
            }
        }

        // Flatten top results for fast quick-selection list
        List<GlobalSearchResultDto> topResults = categoryGroups.stream()
                .flatMap(g -> g.getItems().stream())
                .limit(100)
                .collect(Collectors.toList());

        return GlobalSearchResponse.builder()
                .query(q)
                .totalResults(totalCount)
                .categoryGroups(categoryGroups)
                .topResults(topResults)
                .build();
    }

    private List<GlobalSearchResultDto> searchUsers(String q, int limit) {
        List<GlobalSearchResultDto> list = new ArrayList<>();
        try {
            var users = userRepository.searchGlobal(q, PageRequest.of(0, limit, Sort.by(Sort.Direction.ASC, "id")));
            for (var u : users) {
                String fn = u.getFirstName() != null ? u.getFirstName() : "";
                String ln = u.getLastName() != null ? u.getLastName() : "";
                String fullConcat = (fn + " " + ln).trim();
                String name = (u.getName() != null && !u.getName().isBlank()) ? u.getName() : fullConcat;
                String email = u.getEmail() != null ? u.getEmail() : "";
                String role = u.getRole() != null ? u.getRole().name() : "USER";

                boolean match = q.isEmpty()
                        || name.toLowerCase().contains(q)
                        || fn.toLowerCase().contains(q)
                        || ln.toLowerCase().contains(q)
                        || fullConcat.toLowerCase().contains(q)
                        || email.toLowerCase().contains(q)
                        || role.toLowerCase().contains(q);

                if (match) {
                    list.add(GlobalSearchResultDto.builder()
                            .id("user_" + u.getId())
                            .title(fullConcat.isBlank() ? (name.isBlank() ? email : name) : fullConcat)
                            .subtitle(email + " • Role: " + role.replace("ROLE_", ""))
                            .type("User")
                            .category("USERS")
                            .badge(u.isActive() ? "Active" : "Inactive")
                            .badgeColor(u.isActive() ? "green" : "gray")
                            .icon("user")
                            .targetView("users")
                            .targetId(String.valueOf(u.getId()))
                            .build());
                }
                if (list.size() >= limit) break;
            }
        } catch (Exception e) {
            log.warn("Global search user error: {}", e.getMessage());
        }
        return list;
    }

    private List<GlobalSearchResultDto> searchApplications(String q, int limit) {
        List<GlobalSearchResultDto> list = new ArrayList<>();
        try {
            var apps = jobApplicationRepository.searchGlobal(q, PageRequest.of(0, limit, Sort.by(Sort.Direction.ASC, "id")));
            for (var app : apps) {
                String candidateName = (app.getUser() != null)
                        ? (app.getUser().getName() != null && !app.getUser().getName().isBlank() ? app.getUser().getName() : app.getUser().getEmail())
                        : (app.getCandidateNameSnapshot() != null && !app.getCandidateNameSnapshot().isBlank()
                        ? app.getCandidateNameSnapshot() : "Candidate #" + app.getId());
                String jobTitle = (app.getJobTitle() != null && !app.getJobTitle().isBlank())
                        ? app.getJobTitle()
                        : "Job Application";
                String status = app.getStatus() != null ? app.getStatus().name() : "APPLIED";

                if (q.isEmpty() || candidateName.toLowerCase().contains(q) || jobTitle.toLowerCase().contains(q) || status.toLowerCase().contains(q) || String.valueOf(app.getId()).contains(q)) {
                    list.add(GlobalSearchResultDto.builder()
                            .id("app_" + app.getId())
                            .title(candidateName + " — " + jobTitle)
                            .subtitle("Status: " + status + " • Application #" + app.getId())
                            .type("Application")
                            .category("APPLICATIONS")
                            .badge(status)
                            .badgeColor("OFFER".equalsIgnoreCase(status) ? "green" : ("REJECTED".equalsIgnoreCase(status) ? "red" : "blue"))
                            .icon("file-text")
                            .targetView("applications")
                            .targetId(String.valueOf(app.getId()))
                            .build());
                }
                if (list.size() >= limit) break;
            }
        } catch (Exception e) {
            log.warn("Global search application error: {}", e.getMessage());
        }
        return list;
    }

    private List<GlobalSearchResultDto> searchInterviews(String q, int limit) {
        List<GlobalSearchResultDto> list = new ArrayList<>();
        try {
            var interviews = interviewRepository.searchGlobal(q, PageRequest.of(0, limit, Sort.by(Sort.Direction.ASC, "id")));
            for (var it : interviews) {
                String candidateName = (it.getApplication() != null && it.getApplication().getUser() != null)
                        ? (it.getApplication().getUser().getName() != null ? it.getApplication().getUser().getName() : it.getApplication().getUser().getEmail())
                        : "Interview Candidate #" + it.getId();
                String jobTitle = (it.getApplication() != null && it.getApplication().getJobTitle() != null)
                        ? it.getApplication().getJobTitle()
                        : ("Round " + (it.getRound() != null ? it.getRound().name() : "1"));
                String status = it.getStatus() != null ? it.getStatus().name() : "SCHEDULED";

                if (q.isEmpty() || candidateName.toLowerCase().contains(q) || jobTitle.toLowerCase().contains(q) || status.toLowerCase().contains(q)) {
                    list.add(GlobalSearchResultDto.builder()
                            .id("int_" + it.getId())
                            .title("Interview: " + candidateName)
                            .subtitle(jobTitle + " • " + status)
                            .type("Interview")
                            .category("INTERVIEWS")
                            .badge(status)
                            .badgeColor("COMPLETED".equalsIgnoreCase(status) ? "green" : ("CANCELLED".equalsIgnoreCase(status) ? "red" : "orange"))
                            .icon("calendar")
                            .targetView("interviews")
                            .targetId(String.valueOf(it.getId()))
                            .build());
                }
                if (list.size() >= limit) break;
            }
        } catch (Exception e) {
            log.warn("Global search interview error: {}", e.getMessage());
        }
        return list;
    }

    private List<GlobalSearchResultDto> searchCompanies(String q, int limit) {
        List<GlobalSearchResultDto> list = new ArrayList<>();
        try {
            var companies = companyRepository.searchGlobal(q, PageRequest.of(0, limit, Sort.by(Sort.Direction.ASC, "id")));
            for (var c : companies) {
                String compName = c.getName() != null ? c.getName() : "Company #" + c.getId();
                String domain = c.getDomain() != null ? c.getDomain() : "Enterprise Tenant";
                String status = c.getVerification() != null ? c.getVerification() : "UNVERIFIED";

                if (q.isEmpty() || compName.toLowerCase().contains(q) || domain.toLowerCase().contains(q) || status.toLowerCase().contains(q)) {
                    list.add(GlobalSearchResultDto.builder()
                            .id("comp_" + c.getId())
                            .title(compName)
                            .subtitle(domain + " • Status: " + status)
                            .type("Company")
                            .category("COMPANIES")
                            .badge(status)
                            .badgeColor("VERIFIED".equalsIgnoreCase(status) ? "green" : "orange")
                            .icon("building")
                            .targetView("companies")
                            .targetId(String.valueOf(c.getId()))
                            .build());
                }
                if (list.size() >= limit) break;
            }
        } catch (Exception e) {
            log.warn("Global search company error: {}", e.getMessage());
        }
        return list;
    }

    private List<GlobalSearchResultDto> searchNavigation(String q, int limit) {
        List<GlobalSearchResultDto> list = new ArrayList<>();
        for (var nav : SYSTEM_NAV_ITEMS) {
            if (q.isEmpty() || nav.title().toLowerCase().contains(q) || nav.subtitle().toLowerCase().contains(q) || nav.targetView().toLowerCase().contains(q)) {
                list.add(GlobalSearchResultDto.builder()
                        .id("nav_" + nav.targetView())
                        .title(nav.title())
                        .subtitle(nav.subtitle())
                        .type("Navigation")
                        .category("NAVIGATION")
                        .badge("Jump To View")
                        .badgeColor("purple")
                        .icon(nav.icon())
                        .targetView(nav.targetView())
                        .targetId(nav.targetView())
                        .build());
            }
            if (list.size() >= limit) break;
        }
        return list;
    }

    private List<GlobalSearchResultDto> searchAuditLogs(String q, int limit) {
        List<GlobalSearchResultDto> list = new ArrayList<>();
        try {
            var logs = auditLogRepository.searchGlobal(q, PageRequest.of(0, limit));
            for (var logItem : logs) {
                String action = logItem.getAction() != null ? logItem.getAction() : "EVENT";
                String details = logItem.getDetails() != null ? logItem.getDetails() : "";
                String user = logItem.getActorEmail() != null ? logItem.getActorEmail() : "System";

                if (q.isEmpty() || action.toLowerCase().contains(q) || details.toLowerCase().contains(q) || user.toLowerCase().contains(q)) {
                    list.add(GlobalSearchResultDto.builder()
                            .id("log_" + logItem.getId())
                            .title(action)
                            .subtitle(details + " • By: " + user)
                            .type("Audit Log")
                            .category("LOGS")
                            .badge("Log Event")
                            .badgeColor("gray")
                            .icon("list")
                            .targetView("audit-logs")
                            .targetId(String.valueOf(logItem.getId()))
                            .build());
                }
                if (list.size() >= limit) break;
            }
        } catch (Exception e) {
            log.warn("Global search audit log error: {}", e.getMessage());
        }
        return list;
    }

    private List<GlobalSearchResultDto> searchBilling(String q, int limit) {
        List<GlobalSearchResultDto> list = new ArrayList<>();
        try {
            // 1. Search dynamic subscription plans
            if (planRepository != null) {
                var plans = planRepository.searchGlobal(q, PageRequest.of(0, limit));
                for (var plan : plans) {
                    String pName = plan.getName() != null ? plan.getName() : "";
                    String pCode = plan.getCode() != null ? plan.getCode() : "";
                    String pDesc = plan.getDescription() != null ? plan.getDescription() : "";
                    if (q.isEmpty() || pName.toLowerCase().contains(q) || pCode.toLowerCase().contains(q) || pDesc.toLowerCase().contains(q)) {
                        String status = plan.getStatus() != null ? plan.getStatus().name() : "ACTIVE";
                        String priceFormatted = (plan.getCurrency() != null ? plan.getCurrency() : "INR") + " " + plan.getPrice() + "/" + (plan.getBillingInterval() != null ? plan.getBillingInterval().name().toLowerCase() : "mo");
                        list.add(GlobalSearchResultDto.builder()
                                .id("plan_" + plan.getId())
                                .title(pName + " (" + pCode + ")")
                                .subtitle(priceFormatted + " • " + (plan.getAudience() != null ? plan.getAudience().name() : "PLAN"))
                                .type("Subscription Plan")
                                .category("BILLING")
                                .badge(status)
                                .badgeColor("ACTIVE".equalsIgnoreCase(status) ? "green" : "gray")
                                .icon("credit-card")
                                .targetView("billing")
                                .targetId(String.valueOf(plan.getId()))
                                .build());
                    }
                    if (list.size() >= limit) break;
                }
            }

            // 2. Search dynamic subscriptions
            if (subscriptionRepository != null && list.size() < limit) {
                var subs = subscriptionRepository.searchGlobalSubscriptions(q,
                        PageRequest.of(0, Math.max(1, limit - list.size())));
                for (var sub : subs) {
                    String subId = String.valueOf(sub.getId());
                    String status = sub.getStatus() != null ? sub.getStatus().name() : "UNKNOWN";
                    String pCode = sub.getPlanName() != null ? sub.getPlanName() : "Subscription";
                    String compName = sub.getCompanyName() != null ? sub.getCompanyName()
                            : (sub.getCompanyId() != null ? "Company #" + sub.getCompanyId()
                            : (sub.getUserId() != null ? "User #" + sub.getUserId() : "Account"));

                    if (q.isEmpty() || compName.toLowerCase().contains(q) || subId.toLowerCase().contains(q) || pCode.toLowerCase().contains(q) || status.toLowerCase().contains(q)) {
                        list.add(GlobalSearchResultDto.builder()
                                .id("sub_" + subId)
                                .title(compName + " — " + pCode)
                                .subtitle("Sub #" + subId + " • Status: " + status)
                                .type("Subscription")
                                .category("BILLING")
                                .badge(status)
                                .badgeColor("ACTIVE".equalsIgnoreCase(status) ? "green" : "red")
                                .icon("credit-card")
                                .targetView("billing")
                                .targetId(subId)
                                .build());
                    }
                    if (list.size() >= limit) break;
                }
            }
        } catch (Exception e) {
            log.warn("Global search billing error: {}", e.getMessage());
        }
        return list;
    }
}
