package com.hyrrapp.modules.integration.sync.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.dto.IntegrationInstanceDto;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.*;
import com.hyrrapp.modules.integration.sync.dto.CreateSynchronizationRunRequest;
import com.hyrrapp.modules.integration.sync.entity.SynchronizationRun;
import com.hyrrapp.modules.integration.sync.repository.SynchronizationRunRepository;
import com.hyrrapp.modules.integration.sync.service.impl.SynchronizationServiceImpl;
import com.hyrrapp.modules.integration.sync.worker.SynchronizationWorker;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(org.mockito.junit.jupiter.MockitoExtension.class)
class SynchronizationServiceImplTest {
    @Mock IntegrationInstanceRepository instanceRepository;
    @Mock IntegrationInstanceService instanceService;
    @Mock IntegrationAuthorizationService authorizationService;
    @Mock IntegrationAdapterRegistry adapterRegistry;
    @Mock SynchronizationRunRepository runRepository;
    @Mock SynchronizationWorker worker;
    @Mock IntegrationAdapter adapter;
    @Mock UserPrincipal principal;
    SynchronizationServiceImpl service;

    @BeforeEach void setUp() {
        service = new SynchronizationServiceImpl(instanceRepository, instanceService, authorizationService, adapterRegistry, runRepository, worker);
        IntegrationInstance instance = IntegrationInstance.builder().id(7L).providerId("greenhouse-ats").name("Greenhouse").scope(IntegrationScope.COMPANY).companyId(9L).build();
        when(instanceService.getInstanceById(principal, 7L)).thenReturn(IntegrationInstanceDto.builder().id(7L).build());
        when(instanceRepository.findById(7L)).thenReturn(Optional.of(instance));
        when(authorizationService.hasCapability(eq(principal), any(), eq(IntegrationScope.COMPANY), eq(9L))).thenReturn(true);
        when(adapterRegistry.getRequiredAdapter("greenhouse-ats")).thenReturn(adapter);
        lenient().when(adapter.supportsOperation(anyString())).thenAnswer(invocation -> "READ_CANDIDATES".equals(invocation.getArgument(0)));
        lenient().when(principal.getUsername()).thenReturn("recruiter@example.test");
        lenient().when(runRepository.findByActiveKey(anyString())).thenReturn(Optional.empty());
        lenient().when(runRepository.saveAndFlush(any())).thenAnswer(invocation -> { SynchronizationRun run = invocation.getArgument(0); run.setId(42L); return run; });
    }

    @Test void queuesSupportedReadOperationAndDoesNotImportRecords() {
        CreateSynchronizationRunRequest request = new CreateSynchronizationRunRequest();
        request.setOperation("read_candidates");
        var result = service.create(principal, 7L, request);
        assertThat(result.getStatus()).isEqualTo(com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus.QUEUED);
        assertThat(result.getRecordsImported()).isZero();
        verify(worker).executeAsync(42L);
    }

    @Test void rejectsUnsupportedOrDiagnosticOnlyOperation() {
        CreateSynchronizationRunRequest request = new CreateSynchronizationRunRequest();
        request.setOperation("TEST_CONNECTION");
        assertThatThrownBy(() -> service.create(principal, 7L, request)).isInstanceOf(com.hyrrapp.common.exception.BadRequestException.class);
        verifyNoInteractions(worker);
    }

    @Test void rejectsProductivityOperationFromRecruitmentSyncEndpoint() {
        CreateSynchronizationRunRequest request = new CreateSynchronizationRunRequest();
        request.setOperation("READ_CHANNELS");
        assertThatThrownBy(() -> service.create(principal, 7L, request))
                .isInstanceOf(com.hyrrapp.common.exception.BadRequestException.class);
        verifyNoInteractions(worker);
    }
}
