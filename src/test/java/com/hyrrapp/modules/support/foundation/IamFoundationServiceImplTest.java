package com.hyrrapp.modules.support.foundation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.support.foundation.dto.IamFoundationDtos;
import com.hyrrapp.modules.support.foundation.entity.IamFoundationEvidenceEntity;
import com.hyrrapp.modules.support.foundation.repository.IamFoundationEvidenceRepository;
import com.hyrrapp.modules.support.foundation.service.impl.IamFoundationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.boot.info.BuildProperties;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IamFoundationServiceImplTest {

    private Environment environment;
    private IamFoundationEvidenceRepository evidenceRepository;
    private IamFoundationServiceImpl service;

    @BeforeEach
    void setUp() {
        environment = mock(Environment.class);
        evidenceRepository = mock(IamFoundationEvidenceRepository.class);
        ObjectProvider<BuildProperties> buildProperties = mock(ObjectProvider.class);
        when(environment.getProperty("spring.application.name", "hyrrapp")).thenReturn("hyrrapp");
        when(environment.getActiveProfiles()).thenReturn(new String[0]);
        when(environment.getProperty(any(String.class))).thenReturn(null);
        when(evidenceRepository.count()).thenReturn(0L);
        when(evidenceRepository.findTop100ByOrderByVerifiedAtDesc()).thenReturn(List.of());
        when(evidenceRepository.save(any(IamFoundationEvidenceEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        service = new IamFoundationServiceImpl(environment, buildProperties, evidenceRepository,
                new ObjectMapper().registerModule(new JavaTimeModule()));
    }

    @Test
    void summaryReportsConflictsWithoutChangingAuthorizationState() {
        IamFoundationDtos.FoundationSummary summary = service.getSummary();

        assertThat(summary.readiness()).isEqualTo("NO_GO");
        assertThat(summary.conflicts()).contains("AUTH-IDENTITY-MULTIPLE-AUTHORITIES");
        assertThat(summary.baseline().applicationName()).isEqualTo("hyrrapp");
    }

    @Test
    void verificationPersistsOnlySanitizedFoundationEvidence() {
        IamFoundationDtos.FoundationSummary summary = service.verify("security-admin", new IamFoundationDtos.VerificationRequest("baseline"));

        assertThat(summary.services()).isNotEmpty();
        org.mockito.Mockito.verify(evidenceRepository, org.mockito.Mockito.atLeast(1))
                .save(any(IamFoundationEvidenceEntity.class));
    }
}
