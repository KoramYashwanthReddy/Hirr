package com.hyrrapp.modules.support.knowledge.service;

import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

@Service
public class KnowledgeContentSanitizer {

    private static final Pattern SCRIPT_TAG_PATTERN = Pattern.compile("(?i)<script[\\s\\S]*?>[\\s\\S]*?<\\/script>");
    private static final Pattern JAVASCRIPT_URI_PATTERN = Pattern.compile("(?i)javascript:");
    private static final Pattern ON_EVENT_PATTERN = Pattern.compile("(?i)\\son\\w+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)");
    private static final Pattern IFRAME_PATTERN = Pattern.compile("(?i)<iframe[\\s\\S]*?>[\\s\\S]*?<\\/iframe>");

    public String sanitizeHtml(String rawHtml) {
        if (rawHtml == null || rawHtml.isBlank()) {
            return "";
        }

        String cleaned = SCRIPT_TAG_PATTERN.matcher(rawHtml).replaceAll("");
        cleaned = IFRAME_PATTERN.matcher(cleaned).replaceAll("");
        cleaned = ON_EVENT_PATTERN.matcher(cleaned).replaceAll("");
        cleaned = JAVASCRIPT_URI_PATTERN.matcher(cleaned).replaceAll("blocked-uri:");
        return cleaned.trim();
    }

    public String sanitizeHtmlContent(String rawHtml) {
        return sanitizeHtml(rawHtml);
    }

    public String sanitizePlainText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String cleaned = sanitizeHtml(rawText);
        return cleaned.replaceAll("(?i)<script\\b[^>]*>", "").replaceAll("(?i)</script>", "").trim();
    }

    public int calculateEstimatedReadTime(String content) {
        if (content == null || content.isBlank()) {
            return 1;
        }
        String textOnly = content.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
        String[] words = textOnly.split(" ");
        int count = words.length;
        int minutes = (int) Math.ceil((double) count / 200.0);
        return Math.max(1, minutes);
    }
}

