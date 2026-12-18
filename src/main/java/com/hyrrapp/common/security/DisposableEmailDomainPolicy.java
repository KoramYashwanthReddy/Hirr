package com.hyrrapp.common.security;

import java.net.IDN;
import java.util.Set;

/** Deterministic guard for known temporary inboxes; a central domain-intelligence source remains preferable. */
public final class DisposableEmailDomainPolicy {
    private static final Set<String> BLOCKED = Set.of(
            "10minutemail.com", "10minutemail.net", "20minutemail.com", "dispostable.com",
            "emailondeck.com", "fakeinbox.com", "getnada.com", "guerrillamail.com",
            "guerrillamailblock.com", "maildrop.cc", "mailinator.com", "mintemail.com",
            "mohmal.com", "mytemp.email", "sharklasers.com", "temp-mail.org", "tempmail.com",
            "tempmail.net", "throwaway.email", "trashmail.com", "yopmail.com", "yopmail.fr",
            "mailnesia.com", "tempr.email", "discard.email", "mailcatch.com", "spamgourmet.com",
            "inboxkitten.com", "33mail.com", "anonbox.net", "burnermail.io", "mailsac.com",
            "tempinbox.com", "tempmailo.com", "emailfake.com", "getairmail.com", "tmail.com",
            "mail-temporaire.fr", "jetable.org", "wegwerfmail.de", "wegwerfemail.de"
    );

    private DisposableEmailDomainPolicy() {}

    public static boolean isDisposable(String email) {
        if (email == null) return false;
        int at = email.lastIndexOf('@');
        if (at <= 0 || at == email.length() - 1) return false;
        try {
            String domain = IDN.toASCII(email.substring(at + 1).trim()).toLowerCase(java.util.Locale.ROOT);
            return BLOCKED.stream().anyMatch(blocked -> domain.equals(blocked) || domain.endsWith("." + blocked));
        } catch (IllegalArgumentException invalidDomain) {
            return false;
        }
    }
}
