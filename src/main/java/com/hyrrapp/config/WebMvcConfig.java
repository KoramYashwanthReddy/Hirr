package com.hyrrapp.config;

import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.ConflictResolutionStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.common.versioning.ApiDeprecationInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final ApiDeprecationInterceptor apiDeprecationInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(apiDeprecationInterceptor)
                .addPathPatterns("/api/**");
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(String.class, CompanyRole.class, CompanyRole::fromString);
        registry.addConverter(String.class, ConflictResolutionStatus.class, ConflictResolutionStatus::fromString);
        registry.addConverter(String.class, CalendarEventType.class, CalendarEventType::fromString);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/", "classpath:/public/", "classpath:/resources/", "classpath:/META-INF/resources/");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // ── Auth Pages Mappings ──
        addRoute(registry, "/auth/login", "/auth/login/index.html");
        addRoute(registry, "/auth/login/", "/auth/login/index.html");
        addRoute(registry, "/login", "/auth/login/index.html");
        addRoute(registry, "/login/", "/auth/login/index.html");
        addRoute(registry, "/login.html", "/auth/login/index.html");
        addRoute(registry, "/admin/login", "/auth/login/index.html");
        addRoute(registry, "/admin/login/", "/auth/login/index.html");

        addRoute(registry, "/auth/register", "/auth/register/index.html");
        addRoute(registry, "/auth/register/", "/auth/register/index.html");
        addRoute(registry, "/register", "/auth/register/index.html");
        addRoute(registry, "/register/", "/auth/register/index.html");

        addRoute(registry, "/auth/forgot-password", "/auth/forgot-password/index.html");
        addRoute(registry, "/auth/forgot-password/", "/auth/forgot-password/index.html");
        addRoute(registry, "/forgot-password", "/auth/forgot-password/index.html");
        addRoute(registry, "/forgot-password/", "/auth/forgot-password/index.html");
        addRoute(registry, "/forgot-password.html", "/auth/forgot-password/index.html");

        addRoute(registry, "/auth/reset-password", "/auth/reset-password/index.html");
        addRoute(registry, "/auth/reset-password/", "/auth/reset-password/index.html");
        addRoute(registry, "/auth/reset-password.html", "/auth/reset-password/index.html");
        addRoute(registry, "/reset-password", "/auth/reset-password/index.html");
        addRoute(registry, "/reset-password/", "/auth/reset-password/index.html");
        addRoute(registry, "/reset-password.html", "/auth/reset-password/index.html");

        addRoute(registry, "/auth/oauth-callback", "/auth/oauth-callback/index.html");
        addRoute(registry, "/auth/oauth-callback/", "/auth/oauth-callback/index.html");

        addRoute(registry, "/auth/device-trust", "/auth/device-trust/index.html");
        addRoute(registry, "/auth/device-trust/", "/auth/device-trust/index.html");
        addRoute(registry, "/auth/device-trust.html", "/auth/device-trust/index.html");
        addRoute(registry, "/device-trust", "/auth/device-trust/index.html");
        addRoute(registry, "/device-trust/", "/auth/device-trust/index.html");
        addRoute(registry, "/device-trust.html", "/auth/device-trust/index.html");

        addRoute(registry, "/auth/2fa", "/auth/2fa/index.html");
        addRoute(registry, "/auth/2fa/", "/auth/2fa/index.html");
        addRoute(registry, "/auth/2fa.html", "/auth/2fa/index.html");
        addRoute(registry, "/2fa", "/auth/2fa/index.html");
        addRoute(registry, "/2fa/", "/auth/2fa/index.html");
        addRoute(registry, "/2fa.html", "/auth/2fa/index.html");

        // ── Landing Pages Mappings ──
        addRoute(registry, "/", "/landing/home/index.html");
        addRoute(registry, "/index.html", "/landing/home/index.html");

        String[] landingModules = {
            "about", "blog", "careers", "company-register", "contact",
            "data-policy", "guides", "help-center", "home", "organization",
            "pricing", "privacy", "system-status", "templates", "terms", "trust-center"
        };
        for (String module : landingModules) {
            String targetView = "/landing/" + module + "/index.html";
            addRoute(registry, "/landing/" + module, targetView);
            addRoute(registry, "/landing/" + module + "/", targetView);
            addRoute(registry, "/landing/" + module + ".html", targetView);
            addRoute(registry, "/" + module, targetView);
            addRoute(registry, "/" + module + "/", targetView);
            addRoute(registry, "/" + module + ".html", targetView);
        }

        // ── App Views Mappings ──
        addRoute(registry, "/onboarding", "/app/onboarding/index.html");
        addRoute(registry, "/onboarding/", "/app/onboarding/index.html");
        addRoute(registry, "/onboarding.html", "/app/onboarding/index.html");
        addRoute(registry, "/app/onboarding", "/app/onboarding/index.html");
        addRoute(registry, "/app/onboarding/", "/app/onboarding/index.html");
        addRoute(registry, "/app/onboarding.html", "/app/onboarding/index.html");

        addRoute(registry, "/dashboard", "/app/dashboard/index.html");
        addRoute(registry, "/dashboard/", "/app/dashboard/index.html");
        addRoute(registry, "/dashboard.html", "/app/dashboard/index.html");
        addRoute(registry, "/app/dashboard", "/app/dashboard/index.html");
        addRoute(registry, "/app/dashboard/", "/app/dashboard/index.html");
        addRoute(registry, "/app/dashboard.html", "/app/dashboard/index.html");

        // ── Legacy Company / Company Owner Forwarding ──
        addRoute(registry, "/company", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/company/", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/company.html", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/app/company", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/app/company/", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/app/company.html", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/app/company/index.html", "/app/company-owner/dashboard/dashboard.html");

        // ── Company Owner Mappings ──
        addRoute(registry, "/company-owner", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/company-owner/", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/company-owner.html", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/app/company-owner", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/app/company-owner/", "/app/company-owner/dashboard/dashboard.html");
        addRoute(registry, "/app/company-owner.html", "/app/company-owner/dashboard/dashboard.html");

        String[][] companyOwnerPages = {
            {"dashboard", "dashboard/dashboard.html"},
            {"intelligence", "intelligence/intelligence.html"},
            {"verification-onboarding", "verification-onboarding/verification-onboarding.html"},
            {"recruitment/jobs", "recruitment/jobs/jobs.html"},
            {"recruitment/applications", "recruitment/applications/applications.html"},
            {"recruitment/candidates", "recruitment/candidates/candidates.html"},
            {"recruitment/interviews", "recruitment/interviews/interviews.html"},
            {"recruitment/talent-pool", "recruitment/talent-pool/talent-pool.html"},
            {"analytics", "analytics/analytics.html"},
            {"organization/team-invitations", "organization/team-invitations/team-invitations.html"},
            {"organization/departments", "organization/departments/departments.html"},
            {"organization/roles-permissions", "organization/roles-permissions/roles-permissions.html"},
            {"organization/company-profile", "organization/company-profile/company-profile.html"},
            {"business/subscription-billing", "business/subscription-billing/subscription-billing.html"},
            {"business/usage-limits", "business/usage-limits/usage-limits.html"},
            {"business/invoices", "business/invoices/invoices.html"},
            {"security", "security/security.html"},
            {"audit-logs", "audit-logs/audit-logs.html"},
            {"settings", "settings/settings.html"},
            {"tickets", "tickets/tickets.html"},
            {"profile", "profile/profile.html"}
        };

        for (String[] page : companyOwnerPages) {
            String modPath = page[0];
            String targetView = "/app/company-owner/" + page[1];

            addRoute(registry, "/app/company-owner/" + modPath, targetView);
            addRoute(registry, "/app/company-owner/" + modPath + "/", targetView);
            addRoute(registry, "/app/company-owner/" + modPath + ".html", targetView);
            addRoute(registry, "/company-owner/" + modPath, targetView);
            addRoute(registry, "/company-owner/" + modPath + "/", targetView);
            addRoute(registry, "/company-owner/" + modPath + ".html", targetView);

            if (modPath.contains("/")) {
                String shortName = modPath.substring(modPath.lastIndexOf('/') + 1);
                addRoute(registry, "/app/company-owner/" + shortName, targetView);
                addRoute(registry, "/app/company-owner/" + shortName + "/", targetView);
                addRoute(registry, "/app/company-owner/" + shortName + ".html", targetView);
                addRoute(registry, "/company-owner/" + shortName, targetView);
                addRoute(registry, "/company-owner/" + shortName + "/", targetView);
                addRoute(registry, "/company-owner/" + shortName + ".html", targetView);
            }
        }

        addRoute(registry, "/company-admin", "/app/company-admin/index.html");
        addRoute(registry, "/company-admin/", "/app/company-admin/index.html");
        addRoute(registry, "/company-admin.html", "/app/company-admin/index.html");
        addRoute(registry, "/app/company-admin", "/app/company-admin/index.html");
        addRoute(registry, "/app/company-admin/", "/app/company-admin/index.html");
        addRoute(registry, "/app/company-admin.html", "/app/company-admin/index.html");

        String[] companyAdminModules = {
            "dashboard", "intelligence", "team", "jobs", "applications", "interviews",
            "pipeline", "profile", "reports", "audit", "settings"
        };
        for (String module : companyAdminModules) {
            String targetView = "/app/company-admin/" + module + "/index.html";
            addRoute(registry, "/app/company-admin/" + module, targetView);
            addRoute(registry, "/app/company-admin/" + module + "/", targetView);
            addRoute(registry, "/app/company-admin/" + module + ".html", targetView);
            addRoute(registry, "/company-admin/" + module, targetView);
            addRoute(registry, "/company-admin/" + module + "/", targetView);
            addRoute(registry, "/company-admin/" + module + ".html", targetView);
        }

        // ── Candidate User View Mappings ──
        addRoute(registry, "/user", "/app/user/index.html");
        addRoute(registry, "/user/", "/app/user/index.html");
        addRoute(registry, "/user.html", "/app/user/index.html");
        addRoute(registry, "/app/user", "/app/user/index.html");
        addRoute(registry, "/app/user/", "/app/user/index.html");
        addRoute(registry, "/app/user.html", "/app/user/index.html");

        String[] userModules = {
            "applications", "billing", "calendar", "career-growth", "dashboard",
            "help", "identity", "interviews", "job-detail", "jobs", "messaging",
            "network", "notifications", "profile", "recovery", "resume-builder",
            "search", "settings", "subscription", "template-edit", "template-view",
            "upgrade", "usage", "user-profile", "view-company", "view-profile",
            "webhooks", "workflows"
        };
        for (String module : userModules) {
            String targetView = "/app/user/" + module + "/index.html";
            if ("upgrade".equals(module)) {
                targetView = "/app/user/upgrade/upgrade.html";
            }
            addRoute(registry, "/app/user/" + module, targetView);
            addRoute(registry, "/app/user/" + module + "/", targetView);
            addRoute(registry, "/app/user/" + module + ".html", targetView);
            addRoute(registry, "/user/" + module, targetView);
            addRoute(registry, "/user/" + module + "/", targetView);
            addRoute(registry, "/user/" + module + ".html", targetView);
        }

        // ── Recruiter View Mappings ──
        addRoute(registry, "/recruiter", "/app/recruiter/index.html");
        addRoute(registry, "/recruiter/", "/app/recruiter/index.html");
        addRoute(registry, "/recruiter.html", "/app/recruiter/index.html");
        addRoute(registry, "/app/recruiter", "/app/recruiter/index.html");
        addRoute(registry, "/app/recruiter/", "/app/recruiter/index.html");
        addRoute(registry, "/app/recruiter.html", "/app/recruiter/index.html");

        String[] recruiterModules = {
            "dashboard", "jobs", "candidates", "interviews", "decisions",
            "reports", "notifications", "support", "settings"
        };
        for (String module : recruiterModules) {
            String targetView = "/app/recruiter/" + module + "/index.html";
            addRoute(registry, "/app/recruiter/" + module, targetView);
            addRoute(registry, "/app/recruiter/" + module + "/", targetView);
            addRoute(registry, "/app/recruiter/" + module + ".html", targetView);
            addRoute(registry, "/recruiter/" + module, targetView);
            addRoute(registry, "/recruiter/" + module + "/", targetView);
            addRoute(registry, "/recruiter/" + module + ".html", targetView);
        }

        // ── Hiring Manager View Mappings ──
        addRoute(registry, "/hiring-manager", "/app/hiring-manager/dashboard/index.html");
        addRoute(registry, "/hiring-manager/", "/app/hiring-manager/dashboard/index.html");
        addRoute(registry, "/hiring-manager.html", "/app/hiring-manager/dashboard/index.html");
        addRoute(registry, "/app/hiring-manager", "/app/hiring-manager/dashboard/index.html");
        addRoute(registry, "/app/hiring-manager/", "/app/hiring-manager/dashboard/index.html");
        addRoute(registry, "/app/hiring-manager.html", "/app/hiring-manager/dashboard/index.html");

        String[] hiringManagerModules = {
            "dashboard", "jobs", "candidates", "interviews", "decisions",
            "reports", "notifications", "support", "settings"
        };
        for (String module : hiringManagerModules) {
            String targetView = "/app/hiring-manager/" + module + "/index.html";
            addRoute(registry, "/app/hiring-manager/" + module, targetView);
            addRoute(registry, "/app/hiring-manager/" + module + "/", targetView);
            addRoute(registry, "/app/hiring-manager/" + module + ".html", targetView);
            addRoute(registry, "/hiring-manager/" + module, targetView);
            addRoute(registry, "/hiring-manager/" + module + "/", targetView);
            addRoute(registry, "/hiring-manager/" + module + ".html", targetView);
        }

        // ── Interviewer View Mappings ──
        addRoute(registry, "/interviewer", "/app/interviewer/index.html");
        addRoute(registry, "/interviewer/", "/app/interviewer/index.html");
        addRoute(registry, "/interviewer.html", "/app/interviewer/index.html");
        addRoute(registry, "/app/interviewer", "/app/interviewer/index.html");
        addRoute(registry, "/app/interviewer/", "/app/interviewer/index.html");
        addRoute(registry, "/app/interviewer.html", "/app/interviewer/index.html");

        String[] interviewerModules = {
            "dashboard", "interviews", "evaluations", "schedule", "feedback", "settings"
        };
        for (String module : interviewerModules) {
            String targetView = "/app/interviewer/" + module + "/index.html";
            addRoute(registry, "/app/interviewer/" + module, targetView);
            addRoute(registry, "/app/interviewer/" + module + "/", targetView);
            addRoute(registry, "/app/interviewer/" + module + ".html", targetView);
            addRoute(registry, "/interviewer/" + module, targetView);
            addRoute(registry, "/interviewer/" + module + "/", targetView);
            addRoute(registry, "/interviewer/" + module + ".html", targetView);
        }

        // ── Superadmin View Mappings ──
        addRoute(registry, "/superadmin", "/app/superadmin/dashboard/index.html");
        addRoute(registry, "/superadmin/", "/app/superadmin/dashboard/index.html");
        addRoute(registry, "/superadmin.html", "/app/superadmin/dashboard/index.html");
        addRoute(registry, "/app/superadmin", "/app/superadmin/dashboard/index.html");
        addRoute(registry, "/app/superadmin/", "/app/superadmin/dashboard/index.html");
        addRoute(registry, "/app/superadmin.html", "/app/superadmin/dashboard/index.html");

        String[] superAdminModules = {
            "administrators", "analytics", "api-docs", "applications", "audit-logs",
            "automation", "billing", "cache", "calendar", "communications", "companies", "dashboard",
            "features", "integrations", "interviews", "jobs", "moderation",
            "reports", "settings", "system-diagnostics", "users", "verification",
            "verification-workflow", "verifications"
        };
        for (String module : superAdminModules) {
            addRoute(registry, "/app/superadmin/" + module, "/app/superadmin/" + module + "/index.html");
            addRoute(registry, "/app/superadmin/" + module + "/", "/app/superadmin/" + module + "/index.html");
            addRoute(registry, "/superadmin/" + module, "/app/superadmin/" + module + "/index.html");
            addRoute(registry, "/superadmin/" + module + "/", "/app/superadmin/" + module + "/index.html");
        }

        // ── Superadmin Billing Sub-Consoles Mappings ──
        String[] billingSubModules = {
            "operations", "publishing", "analytics", "retention", "reconciliation"
        };
        for (String sub : billingSubModules) {
            String targetView = "/app/superadmin/billing/" + sub + "/index.html";
            addRoute(registry, "/app/superadmin/billing/" + sub, targetView);
            addRoute(registry, "/app/superadmin/billing/" + sub + "/", targetView);
            addRoute(registry, "/app/superadmin/billing/" + sub + ".html", targetView);
            addRoute(registry, "/superadmin/billing/" + sub, targetView);
            addRoute(registry, "/superadmin/billing/" + sub + "/", targetView);
            addRoute(registry, "/superadmin/billing/" + sub + ".html", targetView);
        }

        // ── Feature Flag Platform Views Mappings ──
        String[][] featureFlagViews = {
            {"environments", "/app/superadmin/environments/environment.html"},
            {"targeting", "/app/superadmin/targeting/targeting.html"},
            {"rollouts", "/app/superadmin/rollouts/rollout.html"},
            {"schedules", "/app/superadmin/schedules/schedule.html"},
            {"company-overrides", "/app/superadmin/company-overrides/company-overrides.html"},
            {"dependencies", "/app/superadmin/dependencies/dependencies.html"},
            {"feature-analytics", "/app/superadmin/feature-analytics/analytics.html"},
            {"feature-audit", "/app/superadmin/feature-audit/audit.html"}
        };
        for (String[] fm : featureFlagViews) {
            String slug = fm[0];
            String view = fm[1];
            addRoute(registry, "/app/superadmin/" + slug, view);
            addRoute(registry, "/app/superadmin/" + slug + "/", view);
            addRoute(registry, "/superadmin/" + slug, view);
            addRoute(registry, "/superadmin/" + slug + "/", view);
        }

        // ── Admin Suite Views Mappings ──
        addRoute(registry, "/app/admin", "/app/admin/index.html");
        addRoute(registry, "/app/admin/", "/app/admin/index.html");
        addRoute(registry, "/admin", "/app/admin/index.html");
        addRoute(registry, "/admin/", "/app/admin/index.html");

        String[] adminModules = {
            "api-docs", "applications", "audit-logs", "automation", "billing",
            "communications", "companies", "dashboard", "features", "integrations",
            "interviews", "navigation", "profile", "reports", "roles-permissions",
            "security", "settings", "support", "system-health", "users"
        };
        for (String module : adminModules) {
            addRoute(registry, "/app/admin/" + module, "/app/admin/" + module + "/index.html");
            addRoute(registry, "/app/admin/" + module + "/", "/app/admin/" + module + "/index.html");
            addRoute(registry, "/admin/" + module, "/app/admin/" + module + "/index.html");
            addRoute(registry, "/admin/" + module + "/", "/app/admin/" + module + "/index.html");
        }

        // ── Shared Integration Platform Views Mappings (Module 04) ──
        addRoute(registry, "/app/integrations", "/app/integrations/index.html");
        addRoute(registry, "/app/integrations/", "/app/integrations/index.html");
        addRoute(registry, "/integrations", "/app/integrations/index.html");
        addRoute(registry, "/integrations/", "/app/integrations/index.html");
        addRoute(registry, "/app/integrations/core", "/app/integrations/core/index.html");
        addRoute(registry, "/app/integrations/core/", "/app/integrations/core/index.html");
        addRoute(registry, "/app/integrations/readiness", "/app/integrations/readiness/index.html");
        addRoute(registry, "/app/integrations/readiness/", "/app/integrations/readiness/index.html");


    }

    private void addRoute(ViewControllerRegistry registry, String urlPath, String targetView) {
        registry.addViewController(urlPath).setViewName("forward:" + targetView);
    }
}
