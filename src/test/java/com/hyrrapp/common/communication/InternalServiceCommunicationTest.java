package com.hyrrapp.common.communication;

import com.hyrrapp.config.CorrelationContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 08 Specification Test: Service Discovery Resolution, Internal HTTP Client Foundation,
 * Request Interception, Tenant Context Propagation, Error Mapping, and Internal Security Filter.
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 08: Service Discovery and Internal Service Communication Test")
public class InternalServiceCommunicationTest {

    private MockMvc mockMvc;

    @Autowired
    private InternalServiceProperties properties;

    @Autowired
    private InternalServiceEndpointResolver endpointResolver;

    @Autowired
    private InternalRestClientFactory clientFactory;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new InternalServicePingController(properties))
                .addFilters(new InternalServiceSecurityFilter(properties))
                .build();
    }

    @AfterEach
    void tearDown() {
        CorrelationContext.clear();
        InternalTenantContext.clear();
    }

    @Nested
    @DisplayName("1. Service Discovery and Endpoint Resolution")
    class ServiceDiscoveryTests {

        @Test
        @DisplayName("Resolves endpoint via explicit configuration when configured")
        void testExplicitEndpointResolution() {
            InternalServiceProperties props = new InternalServiceProperties();
            InternalServiceProperties.ServiceEndpointConfig billingConfig = new InternalServiceProperties.ServiceEndpointConfig();
            billingConfig.setBaseUrl("https://billing.internal.hyrrapp.com:8443/");
            props.getEndpoints().put("billing", billingConfig);

            InternalServiceEndpointResolver resolver = new InternalServiceEndpointResolver(props, new MockEnvironment());
            String resolved = resolver.resolveEndpoint("billing");

            assertThat(resolved).isEqualTo("https://billing.internal.hyrrapp.com:8443");
        }

        @Test
        @DisplayName("Resolves endpoint via platform DNS convention in production and staging")
        void testPlatformDnsResolution() {
            InternalServiceProperties props = new InternalServiceProperties();
            MockEnvironment prodEnv = new MockEnvironment();
            prodEnv.setActiveProfiles("prod");

            InternalServiceEndpointResolver resolver = new InternalServiceEndpointResolver(props, prodEnv);
            String resolved = resolver.resolveEndpoint("jobs");

            assertThat(resolved).isEqualTo("http://hirrapp-jobs:8080");

            MockEnvironment stagingEnv = new MockEnvironment();
            stagingEnv.setActiveProfiles("staging");
            InternalServiceEndpointResolver stagingResolver = new InternalServiceEndpointResolver(props, stagingEnv);
            assertThat(stagingResolver.resolveEndpoint("notification")).isEqualTo("http://hirrapp-notification:8080");
        }

        @Test
        @DisplayName("Resolves endpoint via local development fallback in test/dev profiles")
        void testLocalFallbackResolution() {
            InternalServiceProperties props = new InternalServiceProperties();
            MockEnvironment devEnv = new MockEnvironment();
            devEnv.setActiveProfiles("dev");
            devEnv.setProperty("server.port", "8080");

            InternalServiceEndpointResolver resolver = new InternalServiceEndpointResolver(props, devEnv);
            String resolved = resolver.resolveEndpoint("auth");

            assertThat(resolved).isEqualTo("http://localhost:8080");
        }

        @Test
        @DisplayName("Rejects null or blank target service name")
        void testBlankServiceNameRejection() {
            assertThatThrownBy(() -> endpointResolver.resolveEndpoint(""))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Target service name cannot be blank");

            assertThatThrownBy(() -> endpointResolver.resolveEndpoint(null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("2. Internal Service Request Interceptor and Header Propagation")
    class RequestInterceptorTests {

        @Test
        @DisplayName("Interceptor attaches correlation ID, caller service, internal key, and tenant context")
        void testHeaderInjection() throws Exception {
            String testCorrelationId = "test-trace-id-12345678";
            String testTenantId = "998877";

            CorrelationContext.setCorrelationId(testCorrelationId);
            InternalTenantContext.setTenantId(testTenantId);

            InternalServiceRequestInterceptor interceptor = new InternalServiceRequestInterceptor(
                    "hirrapp-jobs",
                    "my-test-internal-secret-key"
            );

            MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("http://hirrapp-billing/internal/v1/ping"));

            interceptor.intercept(request, new byte[0], (req, body) -> new MockClientHttpResponse(new byte[0], HttpStatus.OK));

            HttpHeaders headers = request.getHeaders();
            assertThat(headers.getFirst(CorrelationContext.HEADER_REQUEST_ID)).isEqualTo(testCorrelationId);
            assertThat(headers.getFirst(CorrelationContext.HEADER_CORRELATION_ID)).isEqualTo(testCorrelationId);
            assertThat(headers.getFirst(InternalTenantContext.HEADER_CALLER_SERVICE)).isEqualTo("hirrapp-jobs");
            assertThat(headers.getFirst(InternalTenantContext.HEADER_INTERNAL_KEY)).isEqualTo("my-test-internal-secret-key");
            assertThat(headers.getFirst(InternalTenantContext.HEADER_TENANT_ID)).isEqualTo(testTenantId);
        }
    }

    @Nested
    @DisplayName("3. Error Mapping and Safe Fault Propagation")
    class ErrorMappingTests {

        @Test
        @DisplayName("InternalServiceErrorHandler maps 404 client error to InternalServiceException")
        void testClientErrorMapping() {
            org.springframework.web.client.RestClient.ResponseSpec.ErrorHandler handler =
                    InternalRestClientFactory.createErrorHandler("billing-service");

            MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("http://hirrapp-billing/invoices/1"));
            MockClientHttpResponse response = new MockClientHttpResponse(
                    "{\"error\":\"NOT_FOUND\",\"message\":\"Invoice not found\"}".getBytes(),
                    HttpStatus.NOT_FOUND
            );

            assertThatThrownBy(() -> handler.handle(request, response))
                    .isInstanceOf(InternalServiceException.class)
                    .satisfies(ex -> {
                        InternalServiceException ise = (InternalServiceException) ex;
                        assertThat(ise.getTargetService()).isEqualTo("billing-service");
                        assertThat(ise.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                        assertThat(ise.getErrorCode()).isEqualTo("CLIENT_ERROR");
                    });
        }

        @Test
        @DisplayName("InternalServiceErrorHandler maps 500 server error to InternalServiceException")
        void testServerErrorMapping() {
            org.springframework.web.client.RestClient.ResponseSpec.ErrorHandler handler =
                    InternalRestClientFactory.createErrorHandler("auth-service");

            MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("http://hirrapp-auth/users/me"));
            MockClientHttpResponse response = new MockClientHttpResponse(
                    "Internal server error occurred".getBytes(),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );

            assertThatThrownBy(() -> handler.handle(request, response))
                    .isInstanceOf(InternalServiceException.class)
                    .satisfies(ex -> {
                        InternalServiceException ise = (InternalServiceException) ex;
                        assertThat(ise.getTargetService()).isEqualTo("auth-service");
                        assertThat(ise.getHttpStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
                        assertThat(ise.getErrorCode()).isEqualTo("SERVER_ERROR");
                    });
        }
    }

    @Nested
    @DisplayName("4. Internal Endpoint Security Filter and Tenant Protection")
    class InternalSecurityFilterTests {

        @Test
        @DisplayName("Requests to /internal/** without internal service key are rejected with 403 Forbidden")
        void testInternalEndpointRejectsMissingKey() throws Exception {
            mockMvc.perform(get("/internal/v1/ping"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("FORBIDDEN"))
                    .andExpect(jsonPath("$.message").value("Missing or invalid internal service credentials"));
        }

        @Test
        @DisplayName("Requests to /internal/** with wrong internal service key are rejected with 403 Forbidden")
        void testInternalEndpointRejectsInvalidKey() throws Exception {
            mockMvc.perform(get("/internal/v1/ping")
                            .header(InternalTenantContext.HEADER_INTERNAL_KEY, "wrong-key-value"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("FORBIDDEN"));
        }

        @Test
        @DisplayName("Requests to /internal/** with valid internal key succeed and reflect caller context")
        void testInternalEndpointSucceedsWithValidKey() throws Exception {
            mockMvc.perform(get("/internal/v1/ping")
                            .header(InternalTenantContext.HEADER_INTERNAL_KEY, properties.getInternalServiceKey())
                            .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-billing")
                            .header(InternalTenantContext.HEADER_TENANT_ID, "42"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.tenantId").value("42"));
        }
    }

    @Nested
    @DisplayName("5. Tenant Context ThreadLocal Invariants")
    class TenantContextTests {

        @Test
        @DisplayName("InternalTenantContext parses valid string and Long companyId")
        void testTenantContextParsing() {
            InternalTenantContext.setTenantId(12345L);
            assertThat(InternalTenantContext.getTenantId()).isEqualTo("12345");
            assertThat(InternalTenantContext.getCompanyId()).isEqualTo(12345L);

            InternalTenantContext.setTenantId("67890");
            assertThat(InternalTenantContext.getTenantId()).isEqualTo("67890");
            assertThat(InternalTenantContext.getCompanyId()).isEqualTo(67890L);

            InternalTenantContext.setTenantId("non-numeric-tenant");
            assertThat(InternalTenantContext.getTenantId()).isEqualTo("non-numeric-tenant");
            assertThat(InternalTenantContext.getCompanyId()).isNull();

            InternalTenantContext.clear();
            assertThat(InternalTenantContext.getTenantId()).isNull();
            assertThat(InternalTenantContext.getCompanyId()).isNull();
        }
    }
}
