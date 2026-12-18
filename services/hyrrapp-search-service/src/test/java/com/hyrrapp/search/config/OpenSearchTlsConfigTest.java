package com.hyrrapp.search.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.net.ssl.SSLContext;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Phase 1: OpenSearch Certificate-Verified TLS Config")
class OpenSearchTlsConfigTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Rejects http:// hosts when tlsEnabled is true")
    void rejectsHttpHostWhenTlsEnabled() {
        OpenSearchProperties props = new OpenSearchProperties();
        props.setEnabled(true);
        props.setTlsEnabled(true);
        props.setHosts("http://opensearch-prod:9200");

        assertThatThrownBy(() -> OpenSearchConfig.parseHosts(props))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("https://");
    }

    @Test
    @DisplayName("Fails closed when configured CA certificate file is missing")
    void failsClosedOnMissingCaCert() {
        OpenSearchProperties props = new OpenSearchProperties();
        props.setEnabled(true);
        props.setTlsEnabled(true);
        props.setSslCaCertPath(tempDir.resolve("missing-ca.crt").toString());

        assertThatThrownBy(() -> OpenSearchConfig.buildSslContext(props))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not readable");
    }

    @Test
    @DisplayName("Builds default SSLContext when TLS is enabled with system truststore")
    void buildsDefaultSslContext() {
        OpenSearchProperties props = new OpenSearchProperties();
        props.setEnabled(true);
        props.setTlsEnabled(true);

        SSLContext ctx = OpenSearchConfig.buildSslContext(props);
        assertThat(ctx).isNotNull();
    }
}
