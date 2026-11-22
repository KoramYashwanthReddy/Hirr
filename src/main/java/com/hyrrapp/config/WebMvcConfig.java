package com.hyrrapp.config;

import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.ConflictResolutionStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.common.versioning.ApiDeprecationInterceptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final ApiDeprecationInterceptor apiDeprecationInterceptor;
    private final Set<String> registeredPaths = new HashSet<>();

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
                .addResourceLocations("file:./frontend/", "classpath:/static/", "classpath:/public/", "classpath:/resources/", "classpath:/META-INF/resources/");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // ── Auth Pages Mappings (React SPA) ──
        addRoute(registry, "/auth/login", "/dist/index.html");
        addRoute(registry, "/auth/login/", "/dist/index.html");
        addRoute(registry, "/auth/login/index.html", "/dist/index.html");
        addRoute(registry, "/login", "/dist/index.html");
        addRoute(registry, "/login/", "/dist/index.html");
        addRoute(registry, "/login.html", "/dist/index.html");
        addRoute(registry, "/admin/login", "/dist/index.html");
        addRoute(registry, "/admin/login/", "/dist/index.html");

        // ── Register Pages Mappings (React SPA) ──
        addRoute(registry, "/auth/register", "/dist/index.html");
        addRoute(registry, "/auth/register/", "/dist/index.html");
        addRoute(registry, "/auth/register/index.html", "/dist/index.html");
        addRoute(registry, "/register", "/dist/index.html");
        addRoute(registry, "/register/", "/dist/index.html");
        addRoute(registry, "/register.html", "/dist/index.html");

        // ── Error Pages Mappings (React SPA) ──
        String[] errorCodes = {"400", "401", "403", "404", "429", "500", "503"};
        for (String code : errorCodes) {
            addRoute(registry, "/" + code, "/dist/index.html");
            addRoute(registry, "/" + code + "/", "/dist/index.html");
            addRoute(registry, "/" + code + ".html", "/dist/index.html");
            addRoute(registry, "/error/" + code, "/dist/index.html");
            addRoute(registry, "/error/" + code + "/", "/dist/index.html");
        }
        addRoute(registry, "/error", "/dist/index.html");
        addRoute(registry, "/error/", "/dist/index.html");
        addRoute(registry, "/unauthorized", "/dist/index.html");
        addRoute(registry, "/unauthorized/", "/dist/index.html");
        addRoute(registry, "/forbidden", "/dist/index.html");
        addRoute(registry, "/forbidden/", "/dist/index.html");

        // —— Forgot Password Pages Mappings (React SPA) ——
        addRoute(registry, "/auth/forgot-password", "/dist/index.html");
        addRoute(registry, "/auth/forgot-password/", "/dist/index.html");
        addRoute(registry, "/auth/forgot-password/index.html", "/dist/index.html");
        addRoute(registry, "/forgot-password", "/dist/index.html");
        addRoute(registry, "/forgot-password/", "/dist/index.html");
        addRoute(registry, "/forgot-password.html", "/dist/index.html");

        // —— Reset Password Pages Mappings (React SPA) ——
        addRoute(registry, "/auth/reset-password", "/dist/index.html");
        addRoute(registry, "/auth/reset-password/", "/dist/index.html");
        addRoute(registry, "/auth/reset-password/index.html", "/dist/index.html");
        addRoute(registry, "/auth/reset-password.html", "/dist/index.html");
        addRoute(registry, "/reset-password", "/dist/index.html");
        addRoute(registry, "/reset-password/", "/dist/index.html");
        addRoute(registry, "/reset-password.html", "/dist/index.html");

        // —— OAuth Callback Pages Mappings (React SPA) ——
        addRoute(registry, "/auth/oauth-callback", "/dist/index.html");
        addRoute(registry, "/auth/oauth-callback/", "/dist/index.html");
        addRoute(registry, "/auth/oauth-callback/index.html", "/dist/index.html");
        addRoute(registry, "/oauth-callback", "/dist/index.html");
        addRoute(registry, "/oauth-callback/", "/dist/index.html");
        addRoute(registry, "/oauth-callback.html", "/dist/index.html");

        // —— Device Trust Pages Mappings (React SPA) ——
        addRoute(registry, "/auth/device-trust", "/dist/index.html");
        addRoute(registry, "/auth/device-trust/", "/dist/index.html");
        addRoute(registry, "/auth/device-trust.html", "/dist/index.html");
        addRoute(registry, "/auth/device-trust/index.html", "/dist/index.html");
        addRoute(registry, "/device-trust", "/dist/index.html");
        addRoute(registry, "/device-trust/", "/dist/index.html");
        addRoute(registry, "/device-trust.html", "/dist/index.html");

        addRoute(registry, "/auth/2fa", "/dist/index.html");
        addRoute(registry, "/auth/2fa/", "/dist/index.html");
        addRoute(registry, "/auth/2fa.html", "/dist/index.html");
        addRoute(registry, "/auth/2fa/index.html", "/dist/index.html");
        addRoute(registry, "/2fa", "/dist/index.html");
        addRoute(registry, "/2fa/", "/dist/index.html");
        addRoute(registry, "/2fa.html", "/dist/index.html");

        // ── Landing Pages Mappings ──
        addRoute(registry, "/", "/dist/index.html");
        addRoute(registry, "/index.html", "/dist/index.html");

        String[] landingModules = {
            "about", "blog", "careers", "company-register", "contact",
            "data-policy", "guides", "help-center", "home", "organization", "organizations",
            "pricing", "privacy", "system-status", "templates", "terms", "trust-center"
        };
        for (String module : landingModules) {
            String targetView = "/dist/index.html";
            addRoute(registry, "/landing/" + module, targetView);
            addRoute(registry, "/landing/" + module + "/", targetView);
            addRoute(registry, "/landing/" + module + ".html", targetView);
            addRoute(registry, "/" + module, targetView);
            addRoute(registry, "/" + module + "/", targetView);
            addRoute(registry, "/" + module + ".html", targetView);
        }

        // ── Welcome & Onboarding Views Mappings (React Dist) ──
        addRoute(registry, "/welcome", "/dist/index.html");
        addRoute(registry, "/welcome/", "/dist/index.html");
        addRoute(registry, "/app/welcome", "/dist/index.html");
        addRoute(registry, "/onboarding", "/dist/index.html");
        addRoute(registry, "/onboarding/", "/dist/index.html");
        addRoute(registry, "/app/onboarding", "/dist/index.html");
        addRoute(registry, "/app/onboarding/", "/dist/index.html");
        addRoute(registry, "/onboarding/role-activation", "/dist/index.html");
        addRoute(registry, "/onboarding/role-activation/", "/dist/index.html");
        addRoute(registry, "/onboarding/verification", "/dist/index.html");
        addRoute(registry, "/onboarding/verification/", "/dist/index.html");

        // ── Specialized System & Administrative Roles Consoles (React SPA) ──
        String[] adminRoleConsoles = {
            "system-admin", "security-admin", "compliance-admin", "audit-admin", "finance-admin",
            "billing-admin", "billing-operations", "refund-disputes", "revenue-tax", "credits-entitlement"
        };
        for (String console : adminRoleConsoles) {
            addRoute(registry, "/" + console, "/dist/index.html");
            addRoute(registry, "/" + console + "/", "/dist/index.html");
            addRoute(registry, "/" + console + "/**", "/dist/index.html");
            addRoute(registry, "/app/" + console, "/dist/index.html");
            addRoute(registry, "/app/" + console + "/", "/dist/index.html");
            addRoute(registry, "/app/" + console + "/**", "/dist/index.html");
        }
        addRoute(registry, "/admin/console", "/dist/index.html");
        addRoute(registry, "/admin/console/", "/dist/index.html");
        addRoute(registry, "/app/admin/console", "/dist/index.html");
        addRoute(registry, "/app/admin/console/", "/dist/index.html");

        // ── App Views Mappings ──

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
            {"business/tax-compliance", "business/tax-compliance/tax-compliance.html"},
            {"business/ledger", "business/ledger/ledger.html"},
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

        // Subscription view aliases
        addRoute(registry, "/app/user/subscription/subscription.html", "/app/user/subscription/index.html");
        addRoute(registry, "/user/subscription/subscription.html", "/app/user/subscription/index.html");
        addRoute(registry, "/app/user/settings/subscription.html", "/app/user/subscription/index.html");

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
            "automation", "billing", "cache", "calendar", "catalog", "communications", "companies", "dashboard",
            "dependencies", "email-template-studio", "environments", "feature-analytics", "feature-audit",
            "features", "governance", "integrations", "interviews", "jobs", "messaging", "moderation",
            "notification-control-center", "observability", "operations", "plan-builder",
            "recommendation-governance", "referrals", "reports", "rollouts", "schedules",
            "search-governance", "settings", "system-diagnostics", "targeting", "users", "verification",
            "verification-workflow", "verifications", "workflow-automation"
        };
        for (String module : superAdminModules) {
            addRoute(registry, "/app/superadmin/" + module, "/app/superadmin/" + module + "/index.html");
            addRoute(registry, "/app/superadmin/" + module + "/", "/app/superadmin/" + module + "/index.html");
            addRoute(registry, "/superadmin/" + module, "/app/superadmin/" + module + "/index.html");
            addRoute(registry, "/superadmin/" + module + "/", "/app/superadmin/" + module + "/index.html");
        }

        // ── Superadmin Referrals Sub-Consoles Mappings ──
        String[] referralSubModules = {
            "analytics", "audit", "disputes", "financial", "investigations", "killswitch", "policies"
        };
        for (String sub : referralSubModules) {
            String targetView = "/app/superadmin/referrals/" + sub + "/index.html";
            addRoute(registry, "/app/superadmin/referrals/" + sub, targetView);
            addRoute(registry, "/app/superadmin/referrals/" + sub + "/", targetView);
            addRoute(registry, "/superadmin/referrals/" + sub, targetView);
            addRoute(registry, "/superadmin/referrals/" + sub + "/", targetView);
        }

        // ── Superadmin Dual-Control Approvals Mapping ──
        addRoute(registry, "/app/superadmin/governance/dual-control", "/app/superadmin/governance/dual-control/index.html");
        addRoute(registry, "/app/superadmin/governance/dual-control/", "/app/superadmin/governance/dual-control/index.html");
        addRoute(registry, "/superadmin/governance/dual-control", "/app/superadmin/governance/dual-control/index.html");
        addRoute(registry, "/superadmin/governance/dual-control/", "/app/superadmin/governance/dual-control/index.html");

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
            "api-docs", "applications", "audit-logs", "automation", "billing", "calendar",
            "communications", "companies", "dashboard", "features", "integrations",
            "interviews", "navigation", "profile", "recommendations", "reports", "roles-permissions",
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

        // ── Auto-Discover and Register All Remaining Views ──
        autoRegisterDiscoveredViews(registry);
    }

    private void autoRegisterDiscoveredViews(ViewControllerRegistry registry) {
        File[] candidateRoots = new File[] {
            new File("./frontend"),
            new File("./target/classes/static"),
            new File("./src/main/resources/static")
        };

        for (File root : candidateRoots) {
            if (root.exists() && root.isDirectory()) {
                scanAndRegisterDirectory(root, root, registry);
                break; // First existing location takes precedence
            }
        }
    }

    private void scanAndRegisterDirectory(File baseDir, File currentDir, ViewControllerRegistry registry) {
        File[] files = currentDir.listFiles();
        if (files == null) return;

        for (File f : files) {
            if (f.isDirectory()) {
                String name = f.getName();
                if (!name.equals("node_modules") && !name.equals(".git") && !name.equals("dist")) {
                    scanAndRegisterDirectory(baseDir, f, registry);
                }
            } else if (f.isFile() && f.getName().toLowerCase().endsWith(".html")) {
                registerHtmlView(baseDir, f, registry);
            }
        }
    }

    private void registerHtmlView(File baseDir, File htmlFile, ViewControllerRegistry registry) {
        String basePath = baseDir.getAbsolutePath().replace('\\', '/');
        String filePath = htmlFile.getAbsolutePath().replace('\\', '/');
        if (!filePath.startsWith(basePath)) return;

        String relPath = filePath.substring(basePath.length());
        if (!relPath.startsWith("/")) {
            relPath = "/" + relPath;
        }

        String targetView = relPath;
        String fileName = htmlFile.getName();
        String parentRelPath = relPath.substring(0, relPath.lastIndexOf('/'));

        if (fileName.equalsIgnoreCase("index.html")) {
            registerVariants(registry, parentRelPath, targetView);
        } else {
            String stem = fileName.substring(0, fileName.length() - 5);
            String stemPath = parentRelPath + "/" + stem;
            registerVariants(registry, stemPath, targetView);

            File indexFile = new File(htmlFile.getParentFile(), "index.html");
            if (!indexFile.exists()) {
                registerVariants(registry, parentRelPath, targetView);
            }
        }
    }

    private void registerVariants(ViewControllerRegistry registry, String path, String targetView) {
        if (path == null || path.isEmpty() || path.equals("/")) return;

        addRoute(registry, path, targetView);
        addRoute(registry, path + "/", targetView);

        if (path.startsWith("/app/")) {
            String shortPath = path.substring(4);
            addRoute(registry, shortPath, targetView);
            addRoute(registry, shortPath + "/", targetView);
        }
    }

    private void addRoute(ViewControllerRegistry registry, String urlPath, String targetView) {
        if (urlPath == null || targetView == null) return;
        // Never forward a path to itself - causes infinite recursion and StackOverflowError
        if (urlPath.equalsIgnoreCase(targetView)) return;
        if (registeredPaths.add(urlPath)) {
            registry.addViewController(urlPath).setViewName("forward:" + targetView);
        }
    }
}
