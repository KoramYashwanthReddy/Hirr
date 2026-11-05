package com.hyrrapp.notification.delivery;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.naming.Context;
import javax.naming.NameNotFoundException;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;

/**
 * Module 21: Sender Identity Authorization & SPF / DKIM / DMARC DNS Authentication Verifier.
 *
 * Provides:
 * 1. Server-side sender identity validation (preventing arbitrary caller From addresses).
 * 2. Deterministic RFC-compliant parsing and verification for SPF, DKIM, and DMARC TXT records.
 * 3. Live JNDI DNS TXT lookup with bounded timeouts that truthfully distinguishes
 *    MISSING_RECORD vs DNS_LOOKUP_FAILED vs CONFIGURED_AND_VALID vs INVALID_OR_CONFLICTING.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SenderAuthenticationAndDnsVerifier {

    private final NotificationEmailProperties emailProperties;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DnsRecordEvaluation {
        private String protocol; // SPF, DKIM, DMARC
        private String queriedHostname;
        private String status; // VALID, MISSING_RECORD, PERMERROR_MULTIPLE_SPF, MALFORMED_OR_UNSAFE, DNS_LOOKUP_FAILED
        private List<String> observedTxtRecords;
        private List<String> findings;
        private Instant evaluatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DomainAuthenticationReport {
        private String sendingDomain;
        private String configuredFromAddress;
        private String dkimSelector;
        private String overallReadiness; // VERIFIED, PARTIAL, BLOCKED
        private DnsRecordEvaluation spfEvaluation;
        private DnsRecordEvaluation dkimEvaluation;
        private DnsRecordEvaluation dmarcEvaluation;
        private Instant generatedAt;
    }

    /**
     * Validates that the requested From address is authorized by server-side configuration
     * and belongs to an approved HirrApp sending identity.
     */
    public boolean isSenderAuthorized(String requestedFromAddress) {
        if (!StringUtils.hasText(requestedFromAddress)) {
            return true; // Defaults to emailProperties.getFrom()
        }
        String normalized = requestedFromAddress.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("\r") || normalized.contains("\n")) {
            return false;
        }
        if (normalized.equalsIgnoreCase(emailProperties.getFrom())) {
            return true;
        }
        if (emailProperties.getApprovedSenderAddresses() == null) {
            return false;
        }
        return emailProperties.getApprovedSenderAddresses().stream()
                .filter(StringUtils::hasText)
                .anyMatch(approved -> approved.trim().equalsIgnoreCase(normalized));
    }

    /**
     * Evaluates SPF TXT records for a sending domain according to RFC 7208.
     * Detects missing records, multiple conflicting v=spf1 records (permerror), and unsafe +all.
     */
    public DnsRecordEvaluation evaluateSpfRecords(String domain, List<String> txtRecords) {
        Instant now = Instant.now();
        List<String> findings = new ArrayList<>();
        if (txtRecords == null || txtRecords.isEmpty()) {
            findings.add("No TXT records found for domain '" + domain + "'; SPF is not configured.");
            return DnsRecordEvaluation.builder()
                    .protocol("SPF")
                    .queriedHostname(domain)
                    .status("MISSING_RECORD")
                    .observedTxtRecords(Collections.emptyList())
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        List<String> spfRecords = txtRecords.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .filter(r -> r.toLowerCase(Locale.ROOT).startsWith("v=spf1"))
                .toList();

        if (spfRecords.isEmpty()) {
            findings.add("TXT records exist on '" + domain + "', but no 'v=spf1' record was found.");
            return DnsRecordEvaluation.builder()
                    .protocol("SPF")
                    .queriedHostname(domain)
                    .status("MISSING_RECORD")
                    .observedTxtRecords(txtRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        if (spfRecords.size() > 1) {
            findings.add("RFC 7208 Section 3.2 violation: Found " + spfRecords.size()
                    + " 'v=spf1' records on '" + domain + "'. Multiple SPF records cause an immediate SPF permerror.");
            return DnsRecordEvaluation.builder()
                    .protocol("SPF")
                    .queriedHostname(domain)
                    .status("PERMERROR_MULTIPLE_SPF")
                    .observedTxtRecords(spfRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        String spf = spfRecords.get(0);
        String lower = spf.toLowerCase(Locale.ROOT);
        if (lower.contains("+all") || lower.endsWith(" all")) {
            findings.add("Unsafe SPF qualifier '+all' detected; allows any host on the internet to spoof '" + domain + "'.");
            return DnsRecordEvaluation.builder()
                    .protocol("SPF")
                    .queriedHostname(domain)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(spfRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        if (!lower.contains("-all") && !lower.contains("~all")) {
            findings.add("SPF record is missing an explicit '-all' (hardfail) or '~all' (softfail) terminal mechanism.");
            return DnsRecordEvaluation.builder()
                    .protocol("SPF")
                    .queriedHostname(domain)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(spfRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        findings.add("Single valid 'v=spf1' record verified with safe terminal enforcement.");
        return DnsRecordEvaluation.builder()
                .protocol("SPF")
                .queriedHostname(domain)
                .status("VALID")
                .observedTxtRecords(spfRecords)
                .findings(findings)
                .evaluatedAt(now)
                .build();
    }

    /**
     * Evaluates DKIM selector TXT records (<selector>._domainkey.<domain>) according to RFC 6376.
     */
    public DnsRecordEvaluation evaluateDkimRecords(String domain, String selector, List<String> txtRecords) {
        Instant now = Instant.now();
        String dkimHost = selector + "._domainkey." + domain;
        List<String> findings = new ArrayList<>();

        if (txtRecords == null || txtRecords.isEmpty()) {
            findings.add("No DKIM TXT record found at '" + dkimHost + "'.");
            return DnsRecordEvaluation.builder()
                    .protocol("DKIM")
                    .queriedHostname(dkimHost)
                    .status("MISSING_RECORD")
                    .observedTxtRecords(Collections.emptyList())
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        String combined = String.join("", txtRecords).trim();
        String lower = combined.toLowerCase(Locale.ROOT);

        if (lower.contains("private key") || lower.contains("-----begin rsa private")) {
            findings.add("CRITICAL SECURITY DEFECT: Private key material detected in public DKIM record!");
            return DnsRecordEvaluation.builder()
                    .protocol("DKIM")
                    .queriedHostname(dkimHost)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(txtRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        if (!lower.contains("v=dkim1") || !lower.contains("p=")) {
            findings.add("Malformed DKIM record at '" + dkimHost + "': requires 'v=DKIM1' and public key tag 'p='.");
            return DnsRecordEvaluation.builder()
                    .protocol("DKIM")
                    .queriedHostname(dkimHost)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(txtRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        // Check that p= is non-empty (an empty p=; indicates a revoked DKIM key)
        int pIdx = lower.indexOf("p=");
        String afterP = combined.substring(pIdx + 2).trim();
        if (afterP.isEmpty() || afterP.startsWith(";")) {
            findings.add("DKIM key at '" + dkimHost + "' has an empty 'p=' tag (revoked key).");
            return DnsRecordEvaluation.builder()
                    .protocol("DKIM")
                    .queriedHostname(dkimHost)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(txtRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        findings.add("DKIM public key record at '" + dkimHost + "' is structurally valid.");
        return DnsRecordEvaluation.builder()
                .protocol("DKIM")
                .queriedHostname(dkimHost)
                .status("VALID")
                .observedTxtRecords(txtRecords)
                .findings(findings)
                .evaluatedAt(now)
                .build();
    }

    /**
     * Evaluates DMARC TXT records (_dmarc.<domain>) according to RFC 7489.
     */
    public DnsRecordEvaluation evaluateDmarcRecords(String domain, List<String> txtRecords) {
        Instant now = Instant.now();
        String dmarcHost = "_dmarc." + domain;
        List<String> findings = new ArrayList<>();

        if (txtRecords == null || txtRecords.isEmpty()) {
            findings.add("No DMARC TXT record found at '" + dmarcHost + "'.");
            return DnsRecordEvaluation.builder()
                    .protocol("DMARC")
                    .queriedHostname(dmarcHost)
                    .status("MISSING_RECORD")
                    .observedTxtRecords(Collections.emptyList())
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        List<String> dmarcRecords = txtRecords.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .filter(r -> r.toLowerCase(Locale.ROOT).startsWith("v=dmarc1"))
                .toList();

        if (dmarcRecords.isEmpty()) {
            findings.add("TXT records found at '" + dmarcHost + "', but none start with 'v=DMARC1'.");
            return DnsRecordEvaluation.builder()
                    .protocol("DMARC")
                    .queriedHostname(dmarcHost)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(txtRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        if (dmarcRecords.size() > 1) {
            findings.add("Multiple 'v=DMARC1' records found at '" + dmarcHost + "'; RFC 7489 requires a single DMARC record.");
            return DnsRecordEvaluation.builder()
                    .protocol("DMARC")
                    .queriedHostname(dmarcHost)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(dmarcRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        String dmarc = dmarcRecords.get(0);
        String lower = dmarc.toLowerCase(Locale.ROOT);
        if (!lower.contains("p=none") && !lower.contains("p=quarantine") && !lower.contains("p=reject")) {
            findings.add("Malformed DMARC record: missing required policy tag 'p=none|quarantine|reject'.");
            return DnsRecordEvaluation.builder()
                    .protocol("DMARC")
                    .queriedHostname(dmarcHost)
                    .status("MALFORMED_OR_UNSAFE")
                    .observedTxtRecords(dmarcRecords)
                    .findings(findings)
                    .evaluatedAt(now)
                    .build();
        }

        findings.add("DMARC record verified at '" + dmarcHost + "'.");
        return DnsRecordEvaluation.builder()
                .protocol("DMARC")
                .queriedHostname(dmarcHost)
                .status("VALID")
                .observedTxtRecords(dmarcRecords)
                .findings(findings)
                .evaluatedAt(now)
                .build();
    }

    /**
     * Performs a live DNS TXT inspection for the configured domain and selector with bounded timeouts.
     * Truthfully reports BLOCKED when records are missing or DNS lookup is unreachable.
     */
    public DomainAuthenticationReport inspectLiveDomainAuthentication() {
        String domain = StringUtils.hasText(emailProperties.getVerifiedDomain())
                ? emailProperties.getVerifiedDomain().trim()
                : "hyrrapp.com";
        String selector = StringUtils.hasText(emailProperties.getDkimSelector())
                ? emailProperties.getDkimSelector().trim()
                : "hirrapp-s1";

        DnsRecordEvaluation spf = lookupAndEvaluateSpf(domain);
        DnsRecordEvaluation dkim = lookupAndEvaluateDkim(domain, selector);
        DnsRecordEvaluation dmarc = lookupAndEvaluateDmarc(domain);

        String overall = ("VALID".equals(spf.getStatus())
                && "VALID".equals(dkim.getStatus())
                && "VALID".equals(dmarc.getStatus()))
                ? "VERIFIED"
                : "BLOCKED";

        return DomainAuthenticationReport.builder()
                .sendingDomain(domain)
                .configuredFromAddress(emailProperties.getFrom())
                .dkimSelector(selector)
                .overallReadiness(overall)
                .spfEvaluation(spf)
                .dkimEvaluation(dkim)
                .dmarcEvaluation(dmarc)
                .generatedAt(Instant.now())
                .build();
    }

    private DnsRecordEvaluation lookupAndEvaluateSpf(String domain) {
        try {
            List<String> records = queryTxtRecords(domain);
            return evaluateSpfRecords(domain, records);
        } catch (NameNotFoundException ex) {
            return evaluateSpfRecords(domain, Collections.emptyList());
        } catch (NamingException ex) {
            return DnsRecordEvaluation.builder()
                    .protocol("SPF")
                    .queriedHostname(domain)
                    .status("DNS_LOOKUP_FAILED")
                    .observedTxtRecords(Collections.emptyList())
                    .findings(List.of("DNS lookup failed or blocked in current environment: " + ex.getMessage()))
                    .evaluatedAt(Instant.now())
                    .build();
        }
    }

    private DnsRecordEvaluation lookupAndEvaluateDkim(String domain, String selector) {
        String host = selector + "._domainkey." + domain;
        try {
            List<String> records = queryTxtRecords(host);
            return evaluateDkimRecords(domain, selector, records);
        } catch (NameNotFoundException ex) {
            return evaluateDkimRecords(domain, selector, Collections.emptyList());
        } catch (NamingException ex) {
            return DnsRecordEvaluation.builder()
                    .protocol("DKIM")
                    .queriedHostname(host)
                    .status("DNS_LOOKUP_FAILED")
                    .observedTxtRecords(Collections.emptyList())
                    .findings(List.of("DNS lookup failed or blocked in current environment: " + ex.getMessage()))
                    .evaluatedAt(Instant.now())
                    .build();
        }
    }

    private DnsRecordEvaluation lookupAndEvaluateDmarc(String domain) {
        String host = "_dmarc." + domain;
        try {
            List<String> records = queryTxtRecords(host);
            return evaluateDmarcRecords(domain, records);
        } catch (NameNotFoundException ex) {
            return evaluateDmarcRecords(domain, Collections.emptyList());
        } catch (NamingException ex) {
            return DnsRecordEvaluation.builder()
                    .protocol("DMARC")
                    .queriedHostname(host)
                    .status("DNS_LOOKUP_FAILED")
                    .observedTxtRecords(Collections.emptyList())
                    .findings(List.of("DNS lookup failed or blocked in current environment: " + ex.getMessage()))
                    .evaluatedAt(Instant.now())
                    .build();
        }
    }

    private List<String> queryTxtRecords(String hostname) throws NamingException {
        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        env.put("com.sun.jndi.dns.timeout.initial", "1500");
        env.put("com.sun.jndi.dns.timeout.retries", "1");
        DirContext ctx = new InitialDirContext(env);
        try {
            Attributes attrs = ctx.getAttributes(hostname, new String[]{"TXT"});
            Attribute txtAttr = attrs.get("TXT");
            if (txtAttr == null) {
                return Collections.emptyList();
            }
            List<String> results = new ArrayList<>();
            NamingEnumeration<?> all = txtAttr.getAll();
            while (all.hasMore()) {
                Object val = all.next();
                if (val != null) {
                    String clean = val.toString().replaceAll("^\"|\"$", "").trim();
                    results.add(clean);
                }
            }
            return results;
        } finally {
            try {
                ctx.close();
            } catch (Exception ignored) {
            }
        }
    }
}

