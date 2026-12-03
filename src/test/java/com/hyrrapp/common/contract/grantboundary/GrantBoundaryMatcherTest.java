package com.hyrrapp.common.contract.grantboundary;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.COMPANY;
import static com.hyrrapp.common.contract.grantboundary.GrantAuthorityModels.*;
import static org.junit.jupiter.api.Assertions.*;

class GrantBoundaryMatcherTest {
    @Test void exactBoundaryMatchesOnlyDuringItsValidityAndForItsTenant() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        var boundary = GrantBoundaryEntity.builder().actorId(1L).targetId(2L).tenantId(3L)
                .scopeType("COMPANY").operation("ASSIGN_ROLE").canonicalIdentifier("COMPANY:RECRUITER")
                .status("ACTIVE").validFrom(start).validUntil(start.plusSeconds(60)).approvalReference("approval-1").build();
        var request = new GrantRequest(Operation.ASSIGN_ROLE, 2L, COMPANY, 3L, "COMPANY:RECRUITER", null, "request-1");
        var matcher = new GrantBoundaryMatcher();
        assertTrue(matcher.matches(boundary, request, 1L, start));
        assertFalse(matcher.matches(boundary, request, 1L, start.plusSeconds(60)));
        assertFalse(matcher.matches(boundary, request, 9L, start));
        assertFalse(matcher.matches(boundary, new GrantRequest(Operation.ASSIGN_ROLE, 2L, COMPANY, 4L,
                "COMPANY:RECRUITER", null, "request-1"), 1L, start));
        boundary.setStatus("REVOKED");
        assertFalse(matcher.matches(boundary, request, 1L, start));
    }
}
