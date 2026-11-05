package com.hyrrapp.libtemplate;

import lombok.experimental.UtilityClass;

@UtilityClass
public class LibrarySampleUtil {

    public static String formatResourceIdentifier(String domain, Long id) {
        if (domain == null || domain.isBlank() || id == null) {
            throw new IllegalArgumentException("Domain and ID must be non-empty");
        }
        return "urn:hyrrapp:" + domain.toLowerCase().trim() + ":" + id;
    }
}

