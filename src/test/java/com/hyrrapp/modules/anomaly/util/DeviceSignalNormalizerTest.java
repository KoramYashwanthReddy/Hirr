package com.hyrrapp.modules.anomaly.util;

import com.hyrrapp.modules.anomaly.model.DeviceCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 24: Device Signal Normalizer Tests")
class DeviceSignalNormalizerTest {

    private DeviceSignalNormalizer normalizer;

    @BeforeEach
    void setUp() {
        TrustedNetworkResolver resolver = new TrustedNetworkResolver("127.0.0.1", "secret", "v1");
        normalizer = new DeviceSignalNormalizer(resolver);
    }

    @Test
    @DisplayName("Parses standard desktop browser and OS from User-Agent")
    void shouldParseDesktopBrowserAndOs() {
        String ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

        assertThat(normalizer.parseBrowserFamily(ua)).isEqualTo("Chrome");
        assertThat(normalizer.parseOsFamily(ua)).isEqualTo("Windows");
        assertThat(normalizer.parseDeviceCategory(ua)).isEqualTo(DeviceCategory.DESKTOP);
    }

    @Test
    @DisplayName("Parses mobile browser and OS from User-Agent")
    void shouldParseMobileBrowserAndOs() {
        String ua = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.1 Mobile/15E148 Safari/604.1";

        assertThat(normalizer.parseBrowserFamily(ua)).isEqualTo("Safari");
        assertThat(normalizer.parseOsFamily(ua)).isEqualTo("iOS");
        assertThat(normalizer.parseDeviceCategory(ua)).isEqualTo(DeviceCategory.MOBILE);
    }

    @Test
    @DisplayName("Detects automated crawler/bot from User-Agent")
    void shouldDetectBotUserAgent() {
        String ua = "Googlebot/2.1 (+http://www.google.com/bot.html)";

        assertThat(normalizer.parseBrowserFamily(ua)).isEqualTo("Bot");
        assertThat(normalizer.parseDeviceCategory(ua)).isEqualTo(DeviceCategory.BOT);
    }

    @Test
    @DisplayName("Handles missing or null User-Agent gracefully with UNKNOWN")
    void shouldHandleMissingUserAgentGracefully() {
        assertThat(normalizer.parseBrowserFamily(null)).isEqualTo("UNKNOWN");
        assertThat(normalizer.parseOsFamily(null)).isEqualTo("UNKNOWN");
        assertThat(normalizer.parseDeviceCategory(null)).isEqualTo(DeviceCategory.UNKNOWN);
    }
}

