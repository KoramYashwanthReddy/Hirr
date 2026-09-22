package com.hyrrapp.config;

import com.hyrrapp.modules.company.entity.CompanyRole;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(String.class, CompanyRole.class, CompanyRole::fromString);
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

        addRoute(registry, "/company", "/app/company/index.html");
        addRoute(registry, "/company/", "/app/company/index.html");
        addRoute(registry, "/company.html", "/app/company/index.html");
        addRoute(registry, "/app/company", "/app/company/index.html");
        addRoute(registry, "/app/company/", "/app/company/index.html");
        addRoute(registry, "/app/company.html", "/app/company/index.html");

        addRoute(registry, "/company-admin", "/app/company-admin/index.html");
        addRoute(registry, "/company-admin/", "/app/company-admin/index.html");
        addRoute(registry, "/company-admin.html", "/app/company-admin/index.html");
        addRoute(registry, "/app/company-admin", "/app/company-admin/index.html");
        addRoute(registry, "/app/company-admin/", "/app/company-admin/index.html");
        addRoute(registry, "/app/company-admin.html", "/app/company-admin/index.html");

        addRoute(registry, "/recruiter", "/app/recruiter/index.html");
        addRoute(registry, "/recruiter/", "/app/recruiter/index.html");
        addRoute(registry, "/recruiter.html", "/app/recruiter/index.html");
        addRoute(registry, "/app/recruiter", "/app/recruiter/index.html");
        addRoute(registry, "/app/recruiter/", "/app/recruiter/index.html");
        addRoute(registry, "/app/recruiter.html", "/app/recruiter/index.html");

        addRoute(registry, "/hiring-manager", "/app/hiring-manager/index.html");
        addRoute(registry, "/hiring-manager/", "/app/hiring-manager/index.html");
        addRoute(registry, "/hiring-manager.html", "/app/hiring-manager/index.html");
        addRoute(registry, "/app/hiring-manager", "/app/hiring-manager/index.html");
        addRoute(registry, "/app/hiring-manager/", "/app/hiring-manager/index.html");
        addRoute(registry, "/app/hiring-manager.html", "/app/hiring-manager/index.html");

        addRoute(registry, "/interviewer", "/app/interviewer/index.html");
        addRoute(registry, "/interviewer/", "/app/interviewer/index.html");
        addRoute(registry, "/interviewer.html", "/app/interviewer/index.html");
        addRoute(registry, "/app/interviewer", "/app/interviewer/index.html");
        addRoute(registry, "/app/interviewer/", "/app/interviewer/index.html");
        addRoute(registry, "/app/interviewer.html", "/app/interviewer/index.html");

        addRoute(registry, "/superadmin", "/app/superadmin/index.html");
        addRoute(registry, "/superadmin/", "/app/superadmin/index.html");
        addRoute(registry, "/superadmin.html", "/app/superadmin/index.html");
        addRoute(registry, "/app/superadmin", "/app/superadmin/index.html");
        addRoute(registry, "/app/superadmin/", "/app/superadmin/index.html");
        addRoute(registry, "/app/superadmin.html", "/app/superadmin/index.html");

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
    }

    private void addRoute(ViewControllerRegistry registry, String urlPath, String targetView) {
        registry.addViewController(urlPath).setViewName("forward:" + targetView);
    }
}
