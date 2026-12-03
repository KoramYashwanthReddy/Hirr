package com.hyrrapp.common.incident.service;

import com.hyrrapp.common.incident.dto.Phase01SecurityGateDtos;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class Phase01SecurityGateService {
    public Phase01SecurityGateDtos.Gate evaluate() {
        List<Phase01SecurityGateDtos.Finding> findings = List.of(
                finding("IAM-001", "Multiple authorization authorities", "P1", "OPEN", "IMPLEMENTED_UNVERIFIED", "Module 06", "Module 01 and Module 02 evidence identify core, identity-service, domain, and support authorities."),
                finding("IAM-002", "JWT contract and validation drift", "P1", "OPEN", "IMPLEMENTED_UNVERIFIED", "Module 06", "JWT issuer, claims, signing keys, and service parity remain runtime-unverified."),
                finding("IAM-003", "Tenant isolation not sufficiently verified", "P1", "OPEN", "IMPLEMENTED_UNVERIFIED", "Module 05", "Tenant filters and guards exist, but cross-service negative verification is unavailable."),
                finding("IAM-004", "Incomplete endpoint authorization matrix", "P2", "OPEN", "PARTIAL", "Module 02", "Static inventory exists; deployed runtime mapping and complete enforcement proof remain unavailable."),
                finding("IAM-005", "Divergent role and permission catalogs", "P1", "OPEN", "IMPLEMENTED_UNVERIFIED", "Module 06", "Core, company, service, support, and domain catalogs remain separate."),
                finding("IAM-006", "Security verification environment limitations", "P1", "BLOCKED", "BLOCKED", "Module 03", "Maven dependency resolution and backend verification remain blocked."),
                finding("IAM-007", "Frontend authorization drift", "P2", "OPEN", "PARTIAL", "Module 05", "Frontend build is verified, but runtime route/action parity is not proven."),
                finding("IAM-008", "Cross-service tenant trust weaknesses", "P1", "OPEN", "IMPLEMENTED_UNVERIFIED", "Module 05", "Service trust and tenant propagation parity remain unverified."),
                finding("M05-MAVEN-001", "Backend security verification cannot execute", "P1", "BLOCKED", "BLOCKED", "Module 03", "Maven cannot create the default local repository and isolated dependency downloads are denied.")
        );
        boolean blocking = findings.stream().anyMatch(f -> ("P0".equals(f.severity()) || "P1".equals(f.severity())) && !"VERIFIED_RESOLVED".equals(f.status()));
        return new Phase01SecurityGateDtos.Gate("PHASE-01-AUTHORIZATION-FOUNDATION", blocking ? "NO_GO" : "GO",
                blocking ? "Mandatory P0/P1 security findings or verification blockers remain; readiness override is not supported." : "All mandatory findings are verified resolved.", findings,
                List.of("No unresolved P0/P1 findings", "No known authorization bypass", "Cross-tenant negative tests pass", "Backend and frontend security verification pass", "Independent review recorded"), Instant.now());
    }

    private Phase01SecurityGateDtos.Finding finding(String code, String title, String severity, String status, String evidenceStatus, String owner, String evidence) {
        return new Phase01SecurityGateDtos.Finding(code, title, severity, status, evidenceStatus, owner, evidence);
    }
}
