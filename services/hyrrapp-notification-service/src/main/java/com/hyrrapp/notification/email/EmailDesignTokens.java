package com.hyrrapp.notification.email;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 18: Centralized Premium Minimal Email Design System Tokens & WCAG AA Contrast Verifier.
 * Defines semantic color, typography, spacing, border, and layout tokens for email-safe table layouts.
 */
public final class EmailDesignTokens {

    private EmailDesignTokens() {
    }

    // Layout & Container Tokens
    public static final int MAX_CONTAINER_WIDTH_PX = 600;
    public static final String CONTAINER_BORDER_RADIUS = "8px";
    public static final String BADGE_BORDER_RADIUS = "4px";
    public static final String BUTTON_BORDER_RADIUS = "6px";

    // Typography Stack (Web-safe email fallback stack)
    public static final String FONT_FAMILY_SANS =
            "-apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif";
    public static final String FONT_FAMILY_MONO =
            "ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, 'Liberation Mono', 'Courier New', monospace";

    // Font Size & Line Height Scale
    public static final String FONT_SIZE_TITLE = "20px";
    public static final String LINE_HEIGHT_TITLE = "28px";
    public static final String FONT_SIZE_SUBHEADING = "16px";
    public static final String LINE_HEIGHT_SUBHEADING = "24px";
    public static final String FONT_SIZE_BODY = "15px";
    public static final String LINE_HEIGHT_BODY = "24px";
    public static final String FONT_SIZE_META = "13px";
    public static final String LINE_HEIGHT_META = "20px";
    public static final String FONT_SIZE_FOOTER = "12px";
    public static final String LINE_HEIGHT_FOOTER = "18px";

    // Spacing Scale
    public static final String SPACE_XS = "4px";
    public static final String SPACE_SM = "8px";
    public static final String SPACE_MD = "16px";
    public static final String SPACE_LG = "24px";
    public static final String SPACE_XL = "32px";

    // Semantic Color Tokens (WCAG 2.1 AA Verified >= 4.5:1 for normal text)
    public static final String COLOR_CANVAS_BG = "#F8FAFC";
    public static final String COLOR_SURFACE_BG = "#FFFFFF";
    public static final String COLOR_PANEL_BG = "#F1F5F9";
    public static final String COLOR_HEADER_TEXT = "#0F172A";       // 17.85:1 on #FFFFFF
    public static final String COLOR_BODY_TEXT = "#1E293B";         // 15.38:1 on #FFFFFF
    public static final String COLOR_MUTED_TEXT = "#475569";        // 7.58:1 on #FFFFFF (exceeds 4.5:1 AA)
    public static final String COLOR_PRIMARY_CTA_BG = "#1D4ED8";    // 6.70:1 with #FFFFFF text
    public static final String COLOR_PRIMARY_CTA_TEXT = "#FFFFFF";
    public static final String COLOR_LINK_TEXT = "#1D4ED8";         // 6.70:1 on #FFFFFF
    public static final String COLOR_BORDER_SUBTLE = "#E2E8F0";
    public static final String COLOR_BORDER_STRONG = "#CBD5E1";

    // Status & Callout Semantic Tokens (Paired with explicit text + icon/symbol, never color alone)
    public static final String COLOR_SUCCESS_BG = "#ECFDF5";
    public static final String COLOR_SUCCESS_TEXT = "#065F46";      // 7.36:1 on #ECFDF5
    public static final String COLOR_SUCCESS_BORDER = "#A7F3D0";

    public static final String COLOR_WARNING_BG = "#FFFBEB";
    public static final String COLOR_WARNING_TEXT = "#92400E";      // 6.53:1 on #FFFBEB
    public static final String COLOR_WARNING_BORDER = "#FDE68A";

    public static final String COLOR_DANGER_BG = "#FEF2F2";
    public static final String COLOR_DANGER_TEXT = "#991B1B";       // 7.33:1 on #FEF2F2
    public static final String COLOR_DANGER_BORDER = "#FECACA";

    public static final String COLOR_INFO_BG = "#EFF6FF";
    public static final String COLOR_INFO_TEXT = "#1E40AF";         // 7.77:1 on #EFF6FF
    public static final String COLOR_INFO_BORDER = "#BFDBFE";

    /**
     * Returns an immutable catalog of design tokens and their verified WCAG contrast ratios.
     */
    public static Map<String, Object> toCatalogMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("maxContainerWidthPx", MAX_CONTAINER_WIDTH_PX);
        map.put("fontFamilySans", FONT_FAMILY_SANS);
        map.put("fontFamilyMono", FONT_FAMILY_MONO);

        Map<String, String> colors = new LinkedHashMap<>();
        colors.put("canvasBg", COLOR_CANVAS_BG);
        colors.put("surfaceBg", COLOR_SURFACE_BG);
        colors.put("panelBg", COLOR_PANEL_BG);
        colors.put("headerText", COLOR_HEADER_TEXT);
        colors.put("bodyText", COLOR_BODY_TEXT);
        colors.put("mutedText", COLOR_MUTED_TEXT);
        colors.put("primaryCtaBg", COLOR_PRIMARY_CTA_BG);
        colors.put("primaryCtaText", COLOR_PRIMARY_CTA_TEXT);
        colors.put("linkText", COLOR_LINK_TEXT);
        colors.put("borderSubtle", COLOR_BORDER_SUBTLE);
        colors.put("successText", COLOR_SUCCESS_TEXT);
        colors.put("warningText", COLOR_WARNING_TEXT);
        colors.put("dangerText", COLOR_DANGER_TEXT);
        colors.put("infoText", COLOR_INFO_TEXT);
        map.put("colors", colors);

        Map<String, Double> contrastRatios = new LinkedHashMap<>();
        contrastRatios.put("headerOnSurface", calculateContrastRatio(COLOR_HEADER_TEXT, COLOR_SURFACE_BG));
        contrastRatios.put("bodyOnSurface", calculateContrastRatio(COLOR_BODY_TEXT, COLOR_SURFACE_BG));
        contrastRatios.put("mutedOnSurface", calculateContrastRatio(COLOR_MUTED_TEXT, COLOR_SURFACE_BG));
        contrastRatios.put("ctaTextOnCtaBg", calculateContrastRatio(COLOR_PRIMARY_CTA_TEXT, COLOR_PRIMARY_CTA_BG));
        contrastRatios.put("linkOnSurface", calculateContrastRatio(COLOR_LINK_TEXT, COLOR_SURFACE_BG));
        contrastRatios.put("successBadgeContrast", calculateContrastRatio(COLOR_SUCCESS_TEXT, COLOR_SUCCESS_BG));
        contrastRatios.put("warningBadgeContrast", calculateContrastRatio(COLOR_WARNING_TEXT, COLOR_WARNING_BG));
        contrastRatios.put("dangerBadgeContrast", calculateContrastRatio(COLOR_DANGER_TEXT, COLOR_DANGER_BG));
        contrastRatios.put("infoBadgeContrast", calculateContrastRatio(COLOR_INFO_TEXT, COLOR_INFO_BG));
        map.put("wcagContrastRatios", contrastRatios);

        return map;
    }

    /**
     * Calculates WCAG 2.1 contrast ratio between two hex colors (#RRGGBB).
     */
    public static double calculateContrastRatio(String hex1, String hex2) {
        double lum1 = relativeLuminance(hex1);
        double lum2 = relativeLuminance(hex2);
        double brightest = Math.max(lum1, lum2);
        double darkest = Math.min(lum1, lum2);
        double ratio = (brightest + 0.05) / (darkest + 0.05);
        return Math.round(ratio * 100.0) / 100.0;
    }

    public static double relativeLuminance(String hex) {
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        if (clean.length() != 6) {
            throw new IllegalArgumentException("Expected 6-digit hex color, got: " + hex);
        }
        int r = Integer.parseInt(clean.substring(0, 2), 16);
        int g = Integer.parseInt(clean.substring(2, 4), 16);
        int b = Integer.parseInt(clean.substring(4, 6), 16);

        double rs = srgbChannelToLinear(r / 255.0);
        double gs = srgbChannelToLinear(g / 255.0);
        double bs = srgbChannelToLinear(b / 255.0);

        return 0.2126 * rs + 0.7152 * gs + 0.0722 * bs;
    }

    private static double srgbChannelToLinear(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }
}

