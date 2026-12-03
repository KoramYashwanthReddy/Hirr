package com.hyrrapp.common.incident;

import com.hyrrapp.common.incident.service.Phase01SecurityGateService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Phase01SecurityGateServiceTest {
    @Test
    void mandatoryUnverifiedFindingsKeepPhaseOneNoGo() {
        var gate = new Phase01SecurityGateService().evaluate();
        assertEquals("NO_GO", gate.decision());
        assertTrue(gate.findings().stream().anyMatch(f -> "IAM-001".equals(f.findingCode())));
        assertTrue(gate.findings().stream().anyMatch(f -> "P1".equals(f.severity()) && !"VERIFIED_RESOLVED".equals(f.status())));
    }
}
