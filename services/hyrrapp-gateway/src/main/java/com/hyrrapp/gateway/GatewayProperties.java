package com.hyrrapp.gateway;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.gateway")
public class GatewayProperties {

    private boolean enabled = true;
    private String publicApiPrefix = "/api";
    private boolean stripUntrustedHeaders = true;
    private boolean blockDirectInternalAccess = true;
    private int defaultConnectTimeoutMs = 3000;
    private int defaultReadTimeoutMs = 5000;
    private boolean cutoverIdentity = false;
    /**
     * Independent release gate for identity routing. A cutover request alone must
     * never move authentication traffic before parity and data reconciliation pass.
     */
    private boolean identityCutoverReady = false;
    private boolean cutoverProfile = false;
    private boolean cutoverCompany = false;
    private boolean cutoverInterview = false;
    private boolean cutoverSocial = false;
    private boolean cutoverMessaging = false;
    private boolean cutoverNotification = false;
    private boolean cutoverRecommendation = false;
    private boolean cutoverSearch = false;
    private boolean cutoverGovernance = false;
    private boolean cutoverJobs = false;
    private boolean cutoverApplications = false;
    private Map<String, GatewayRouteDefinition> routes = new HashMap<>();
    private CorsConfig cors = new CorsConfig();

    private TimeoutConfig timeouts = new TimeoutConfig();
    private ResourceLimitConfig limits = new ResourceLimitConfig();
    private ConcurrencyConfig concurrency = new ConcurrencyConfig();

    private java.util.Set<String> approvedTargets = new java.util.HashSet<>(java.util.Set.of(
            "core", "billing", "notification", "auth", "identity", "hyrrapp-identity", "profile", "hyrrapp-profile", "company", "jobs", "application",
            "interview", "social", "messaging", "recommendation", "search", "governance", "local"
    ));

    @Data
    public static class CorsConfig {
        private String[] allowedOrigins = {"http://localhost:3000", "http://localhost:5500", "http://localhost:8080"};
        private String[] allowedMethods = {"GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"};
        private String[] allowedHeaders = {"*"};
        private boolean allowCredentials = true;
    }

    @Data
    public static class TimeoutConfig {
        private int fastApiConnectTimeoutMs = 1000;
        private int fastApiReadTimeoutMs = 2000;

        private int standardApiConnectTimeoutMs = 2000;
        private int standardApiReadTimeoutMs = 4000;

        private int complexApiConnectTimeoutMs = 3000;
        private int complexApiReadTimeoutMs = 8000;

        private int uploadConnectTimeoutMs = 3000;
        private int uploadReadTimeoutMs = 15000;

        private int downloadConnectTimeoutMs = 3000;
        private int downloadReadTimeoutMs = 15000;

        private int webhookConnectTimeoutMs = 2000;
        private int webhookReadTimeoutMs = 5000;
    }

    @Data
    public static class ResourceLimitConfig {
        private long maxDefaultBodySizeBytes = 1_048_576L;     // 1 MB
        private long maxAuthBodySizeBytes = 65_536L;           // 64 KB
        private long maxFormBodySizeBytes = 5_242_880L;        // 5 MB (Job Forms & Applications)
        private long maxUploadBodySizeBytes = 10_485_760L;     // 10 MB (Resumes & Documents)
        private long maxHeaderSizeBytes = 16_384L;             // 16 KB
        private int maxUriLength = 2_048;                      // 2,048 chars
    }

    @Data
    public static class ConcurrencyConfig {
        private int maxTotalConcurrentRequests = 200;
        private int maxConcurrentRequestsPerTarget = 50;
        private int acquisitionTimeoutMs = 1000;
    }
}
