package com.hyrrapp.mfa;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MfaPolicy {
    private final JdbcTemplate jdbc;
    private final boolean enabled;
    private final String mandatory;
    private final String resistant;
    private final int threshold;

    public MfaPolicy(JdbcTemplate jdbc, @Value("${hyrrapp.auth.authenticator-storage-enabled:false}") boolean enabled,
                     @Value("${hyrrapp.auth.mfa.required:}") String mandatory,
                     @Value("${hyrrapp.auth.mfa.phishing-resistant:}") String resistant,
                     @Value("${hyrrapp.auth.mfa.failure-threshold:3}") int threshold) {
        this.jdbc = jdbc;
        this.enabled = enabled;
        this.mandatory = mandatory;
        this.resistant = resistant;
        this.threshold = threshold;
    }

    private boolean matches(String selectors, long id, Object role) {
        return Arrays.stream(selectors.split(",")).map(String::trim).anyMatch(s ->
                "*".equals(s) || s.equals("user:" + id) || s.equals("role:" + role) || (s.startsWith("company:") && member(id, s.substring(8))));
    }

    private boolean member(long id, String company) {
        // Apply the strongest policy across memberships, independent of client tenant headers.
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM company_members WHERE user_id=? AND company_id=? AND status='ACTIVE')
                """, Boolean.class, id, Long.parseLong(company)));
    }

    public boolean allowTrust(long id, Object role) {
        return !mandatory(id, role) && !active(id, "WEBAUTHN");
    }

    public boolean active(long id, String type) {
        return enabled && Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM authenticators WHERE user_id=? AND status='ACTIVE' AND factor_type=?)
                """, Boolean.class, id, type));
    }

    public boolean mandatory(long id, Object role) {
        return matches(mandatory, id, role) || matches(resistant, id, role);
    }

    public boolean challenge(long id, Object role, boolean enrolled, int failures) {
        boolean required = mandatory(id, role);
        boolean key = active(id, "WEBAUTHN");
        if ((required && (!enrolled || (!key && !active(id, "TOTP"))))
                || (matches(resistant, id, role) && !key)) deny();
        return required || key || (enrolled && threshold > 0 && failures >= threshold);
    }

    public void guardFallback(long id, Object role, boolean recovery) {
        if (matches(resistant, id, role) || (mandatory(id, role) && (recovery || !active(id, "TOTP")))
                || (!recovery && active(id, "WEBAUTHN"))) deny();
    }

    public void guardDisable(long id, Object role) {
        if (mandatory(id, role) || active(id, "WEBAUTHN")) deny();
    }

    public void guardRemoval(long id, Object role, String type) {
        if ("WEBAUTHN".equals(type) && matches(resistant, id, role)
                && jdbc.queryForObject("SELECT COUNT(*) FROM authenticators WHERE user_id=? AND status='ACTIVE' AND factor_type='WEBAUTHN'",
                Integer.class, id) <= 1) deny();
    }

    private static void deny() {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A stronger enrolled factor is required by security policy.");
    }
}
