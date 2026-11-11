/**
 * HYRR Super Admin - Referral Command Center API Client (Module 82)
 * Location: frontend/app/superadmin/referrals/referral-command-center.api.js
 */
window.ReferralCommandCenterApi = (function () {
    const BASE_URL = '/api/v1/superadmin/referrals/command-center';

    function getHeaders() {
        let token = null;
        try {
            if (window.storage && typeof window.storage.getToken === 'function') {
                token = window.storage.getToken();
            }
        } catch (e) { }

        if (!token) {
            token = localStorage.getItem('hyrr_token') ||
                localStorage.getItem('hyrr_auth_token') ||
                localStorage.getItem('hyrr_access_token') ||
                localStorage.getItem('auth_token') ||
                localStorage.getItem('token') ||
                localStorage.getItem('careertrack_token') ||
                localStorage.getItem('jwt') ||
                sessionStorage.getItem('token');
        }

        return {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async function handleResponse(res) {
        if (res.status === 401) {
            console.warn('Unauthorized session. Redirecting to login.');
            window.location.replace('/auth/login/');
            throw new Error('Unauthorized');
        }
        if (res.status === 403) {
            throw new Error('Access denied. Super Admin privileges required.');
        }
        if (!res.ok) {
            const errBody = await res.json().catch(() => ({}));
            throw new Error(errBody.message || `HTTP ${res.status}: Request failed`);
        }
        const json = await res.json();
        return json.data !== undefined ? json.data : json;
    }

    return {
        async fetchOverview(preset = '30d', startDate = null, endDate = null) {
            const params = new URLSearchParams();
            if (preset) params.append('preset', preset);
            if (startDate) params.append('startDate', startDate);
            if (endDate) params.append('endDate', endDate);

            const res = await fetch(`${BASE_URL}/overview?${params.toString()}`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchTrends(days = 30, startDate = null, endDate = null) {
            const params = new URLSearchParams();
            if (days) params.append('days', days);
            if (startDate) params.append('startDate', startDate);
            if (endDate) params.append('endDate', endDate);

            const res = await fetch(`${BASE_URL}/trends?${params.toString()}`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchLifecycleBreakdown() {
            const res = await fetch(`${BASE_URL}/lifecycle-breakdown`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchCampaignsSummary() {
            const res = await fetch(`${BASE_URL}/campaigns-summary`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchLedgerSummary(startDate = null, endDate = null) {
            const params = new URLSearchParams();
            if (startDate) params.append('startDate', startDate);
            if (endDate) params.append('endDate', endDate);

            const res = await fetch(`${BASE_URL}/ledger-summary?${params.toString()}`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        },

        async fetchOperationalExceptions() {
            const res = await fetch(`${BASE_URL}/operational-exceptions`, {
                method: 'GET',
                headers: getHeaders()
            });
            return handleResponse(res);
        }
    };
})();

The following is a <SYSTEM_MESSAGE> not actually sent by the user. It is provided by the system as important information to pay attention to.

<SYSTEM_MESSAGE>
[Message] timestamp=2026-11-08T21:48:00Z sender=7c78362d-61d2-462d-b298-4874b26d75b9/task-2034 priority=MESSAGE_PRIORITY_HIGH content=Task id "7c78362d-61d2-462d-b298-4874b26d75b9/task-2034" finished with result:
Command exited with code 0.

Command output:
[INFO] Scanning for projects...
[INFO] 
[INFO] ------------------------< com.hyrrapp:hyrrapp >-------------------------
[INFO] Building  0.0.1-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] 
[INFO] --- cyclonedx:2.9.1:makeAggregateBom (default) @ hyrrapp ---
[INFO] CycloneDX: Resolving Dependencies
[INFO] CycloneDX: Creating BOM version 1.6 with 156 component(s)
[INFO] CycloneDX: Writing and validating BOM (JSON): D:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend\target\classes\META-INF\sbom\application.cdx.json
[WARNING] Unknown keyword meta:enum - you should define your own Meta Schema. If the keyword is irrelevant for validation, just use a NonValidationKeyword or if it should generate annotations AnnotationKeyword
[WARNING] Unknown keyword deprecated - you should define your own Meta Schema. If the keyword is irrelevant for validation, just use a NonValidationKeyword or if it should generate annotations AnnotationKeyword
[INFO]            attaching as hyrrapp-0.0.1-SNAPSHOT-cyclonedx.json
[INFO] 
[INFO] --- resources:3.5.0:resources (default-resources) @ hyrrapp ---
[INFO] Copying 271 resources from src\main\resources to target\classes
[INFO] Copying 1473 resources from frontend to target\classes\static
[INFO] 
[INFO] --- compiler:3.15.0:compile (default-compile) @ hyrrapp ---
[INFO] Recompiling the module because of changed source code.
[INFO] Compiling 6604 source files with javac [debug parameters release 21] to target\classes
[WARNING] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/tenant/TenantContext.java:[29,5] clear() in com.hyrrapp.common.tenant.TenantContext has been deprecated and marked for removal
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/catalog/EventSchemaValidator.java: Some input files use or override a deprecated API.
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/catalog/EventSchemaValidator.java: Recompile with -Xlint:deprecation for details.
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/lifecycle/ApplicationLifecycleEngineImpl.java: Some input files use unchecked or unsafe operations.
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/lifecycle/ApplicationLifecycleEngineImpl.java: Recompile with -Xlint:unchecked for details.
[INFO] 
[INFO] --- resources:3.5.0:testResources (default-testResources) @ hyrrapp ---
[INFO] Copying 1 resource from src\test\resources to target\test-classes
[INFO] 
[INFO] --- compiler:3.15.0:testCompile (default-testCompile) @ hyrrapp ---
[INFO] Recompiling the module because of changed dependency.
[INFO] Compiling 937 source files with javac [debug parameters release 21] to target\test-classes
[WARNING] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/referral/superadmin/controller/SuperAdminReferralCommandCenterControllerTest.java:[21,43] org.springframework.http.converter.json.MappingJackson2HttpMessageConverter in org.springframework.http.converter.json has been deprecated and marked for removal
[WARNING] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/referral/controller/ReferralBudgetAnalyticsControllerTest.java:[59,43] org.springframework.http.converter.json.MappingJackson2HttpMessageConverter in org.springframework.http.converter.json has been deprecated and marked for removal
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule25ScalabilityAndDisasterRecoveryTest.java: Some input files use or override a deprecated API.
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/calendar/controller/CalendarModule25ScalabilityAndDisasterRecoveryTest.java: Recompile with -Xlint:deprecation for details.
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/communication/Module08ServiceRoutingAndHealthCheckTest.java: Some input files use unchecked or unsafe operations.
[INFO] /D:/Projects/Full Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/communication/Module08ServiceRoutingAndHealthCheckTest.java: Recompile with -Xlint:unchecked for details.
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  02:08 min
[INFO] Finished at: 2026-11-09T03:17:59+05:30
[INFO] ------------------------------------------------------------------------

Log: file:///C:/Users/koram/.gemini/antigravity/brain/7c78362d-61d2-462d-b298-4874b26d75b9/.system_generated/tasks/task-2034.log
</SYSTEM_MESSAGE>
