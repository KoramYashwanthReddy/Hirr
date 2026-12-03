package com.hyrrapp.common.contract.jwt;

import com.hyrrapp.config.JwtProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtGovernanceServiceTest {
    @Test
    void exposesStrictAlgorithmAndPurposePolicyWithoutActivatingProductionTrust() {
        JwtProperties properties = new JwtProperties();
        JwtGovernanceDtos.Policy policy = new JwtGovernanceService(properties).policy();
        assertEquals("1.0", policy.contractVersion());
        assertEquals(java.util.List.of("HS256", "HS384", "HS512"), policy.allowedAlgorithms());
        assertTrue(policy.mandatoryClaims().contains("iss"));
        assertFalse(policy.productionActivationEnabled());
    }
}
