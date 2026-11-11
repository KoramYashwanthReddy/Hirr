package com.hyrrapp.modules.anomaly.util;

import com.hyrrapp.modules.anomaly.model.DeviceCategory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Privacy-preserving Device Signal Normalizer (Module 24).
 * Performs coarse, purpose-limited classification based strictly on legitimate User-Agent headers.
 * Explicitly avoids invasive client-side canvas, audio, font, or hardware fingerprinting.
 */
@Component
@RequiredArgsConstructor
public class DeviceSignalNormalizer {

    private final TrustedNetworkResolver networkResolver;

    public String parseBrowserFamily(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "UNKNOWN";
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("edg/") || ua.contains("edge/")) return "Edge";
        if (ua.contains("opr/") || ua.contains("opera")) return "Opera";
        if (ua.contains("chrome") && !ua.contains("chromium")) return "Chrome";
        if (ua.contains("firefox") || ua.contains("fxios")) return "Firefox";
        if (ua.contains("safari") && !ua.contains("chrome")) return "Safari";
        if (ua.contains("bot") || ua.contains("crawler") || ua.contains("spider")) return "Bot";
        return "Other";
    }

    public String parseOsFamily(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "UNKNOWN";
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("windows")) return "Windows";
        if (ua.contains("android")) return "Android";
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ipod")) return "iOS";
        if (ua.contains("mac os") || ua.contains("macintosh")) return "macOS";
        if (ua.contains("cros")) return "ChromeOS";
        if (ua.contains("linux")) return "Linux";
        return "Other";
    }

    public DeviceCategory parseDeviceCategory(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return DeviceCategory.UNKNOWN;
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("bot") || ua.contains("crawler") || ua.contains("spider") || ua.contains("headless")) {
            return DeviceCategory.BOT;
        }
        if (ua.contains("ipad") || ua.contains("tablet")) {
            return DeviceCategory.TABLET;
        }
        if (ua.contains("mobile") || ua.contains("android") || ua.contains("iphone")) {
            return DeviceCategory.MOBILE;
        }
        if (ua.contains("windows") || ua.contains("macintosh") || ua.contains("linux") || ua.contains("cros")) {
            return DeviceCategory.DESKTOP;
        }
        return DeviceCategory.UNKNOWN;
    }

    public String computeClientHmac(String rawClientId) {
        if (rawClientId == null || rawClientId.isBlank()) {
            return null;
        }
        return networkResolver.computeHmac(rawClientId.trim());
    }
}

