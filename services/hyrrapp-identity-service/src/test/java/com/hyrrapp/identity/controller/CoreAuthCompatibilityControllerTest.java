package com.hyrrapp.identity.controller;

import com.hyrrapp.common.communication.InternalRestClientFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class CoreAuthCompatibilityControllerTest {

    @Test
    void oauthCompatibilityPreservesCallbackRequestAndProviderCookieResponse() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://core.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InternalRestClientFactory factory = mock(InternalRestClientFactory.class);
        when(factory.createClient("monolith")).thenReturn(builder.build());

        server.expect(requestTo("http://core.test/api/auth/oauth/GOOGLE/callback?code=auth-code&state=csrf-state"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-token"))
                .andExpect(header(HttpHeaders.COOKIE, "HYRR_OAUTH_TX_nonce=opaque-binding"))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withStatus(org.springframework.http.HttpStatus.OK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.SET_COOKIE, "HYRR_SESSION=rotated; HttpOnly; Secure; SameSite=Lax")
                        .body("{\"success\":true}"));

        MockHttpServletRequest incoming = new MockHttpServletRequest("POST",
                "/api/auth/oauth/GOOGLE/callback");
        incoming.setQueryString("code=auth-code&state=csrf-state");
        incoming.addHeader(HttpHeaders.AUTHORIZATION, "Bearer access-token");
        incoming.addHeader(HttpHeaders.COOKIE, "HYRR_OAUTH_TX_nonce=opaque-binding");
        incoming.addHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        incoming.setContent("{}".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        var response = new CoreAuthCompatibilityController(factory)
                .forwardAuthCompatibilityRequest((HttpServletRequest) incoming);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).asString().isEqualTo("{\"success\":true}");
        assertThat(response.getHeaders().get(HttpHeaders.SET_COOKIE))
                .containsExactly("HYRR_SESSION=rotated; HttpOnly; Secure; SameSite=Lax");
        server.verify();
    }

    @Test
    void trustedDeviceRevocationKeepsDeleteVerbAndAuthenticatedIdentity() throws Exception {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://core.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InternalRestClientFactory factory = mock(InternalRestClientFactory.class);
        when(factory.createClient("monolith")).thenReturn(builder.build());

        server.expect(requestTo("http://core.test/api/auth/trusted-devices/77"))
                .andExpect(method(org.springframework.http.HttpMethod.DELETE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer signed-in-user"))
                .andRespond(withStatus(org.springframework.http.HttpStatus.OK).body("revoked"));

        MockHttpServletRequest incoming = new MockHttpServletRequest("DELETE", "/api/auth/trusted-devices/77");
        incoming.addHeader(HttpHeaders.AUTHORIZATION, "Bearer signed-in-user");
        var response = new CoreAuthCompatibilityController(factory)
                .forwardAuthCompatibilityRequest((HttpServletRequest) incoming);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).asString().isEqualTo("revoked");
        server.verify();
    }
}
