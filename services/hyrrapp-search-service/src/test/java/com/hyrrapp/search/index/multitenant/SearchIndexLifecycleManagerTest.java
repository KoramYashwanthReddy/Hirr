package com.hyrrapp.search.index.multitenant;

import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.ProvisioningResult;
import com.hyrrapp.search.index.candidate.CandidateIndexProvisioner;
import com.hyrrapp.search.index.company.CompanyIndexProvisioner;
import com.hyrrapp.search.index.document.DocumentIndexProvisioner;
import com.hyrrapp.search.index.job.JobIndexProvisioner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.indices.OpenSearchIndicesClient;
import org.opensearch.client.transport.endpoints.BooleanResponse;
import org.springframework.beans.factory.ObjectProvider;

import java.io.IOException;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Module 11: Search Index Lifecycle Manager & Operational Governance Test")
class SearchIndexLifecycleManagerTest {

    private CanonicalIndexRegistry indexRegistry;
    private TenantContextValidator tenantValidator;
    private CandidateIndexProvisioner candidateProvisioner;
    private JobIndexProvisioner jobProvisioner;
    private CompanyIndexProvisioner companyProvisioner;
    private DocumentIndexProvisioner documentProvisioner;
    private OpenSearchProperties properties;
    private ObjectProvider<OpenSearchClient> clientProvider;
    private OpenSearchClient mockClient;
    private OpenSearchIndicesClient mockIndicesClient;
    private SearchIndexLifecycleManager lifecycleManager;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        indexRegistry = new CanonicalIndexRegistry();
        tenantValidator = new TenantContextValidator();
        candidateProvisioner = mock(CandidateIndexProvisioner.class);
        jobProvisioner = mock(JobIndexProvisioner.class);
        companyProvisioner = mock(CompanyIndexProvisioner.class);
        documentProvisioner = mock(DocumentIndexProvisioner.class);
        properties = new OpenSearchProperties();
        clientProvider = mock(ObjectProvider.class);
        mockClient = mock(OpenSearchClient.class);
        mockIndicesClient = mock(OpenSearchIndicesClient.class);

        when(mockClient.indices()).thenReturn(mockIndicesClient);
        lifecycleManager = new SearchIndexLifecycleManager(
                indexRegistry,
                tenantValidator,
                candidateProvisioner,
                jobProvisioner,
                companyProvisioner,
                documentProvisioner,
                properties,
                clientProvider
        );
    }

    @Test
    @DisplayName("Provision All: Orchestrates provisioning across all 4 families and updates registry to ACTIVE")
    void testProvisionAll_success() {
        when(candidateProvisioner.provisionIndex()).thenReturn(ProvisioningResult.created("hirrapp_candidates_v1"));
        when(jobProvisioner.provisionIndex()).thenReturn(ProvisioningResult.created("hirrapp_jobs_v1"));
        when(companyProvisioner.provisionIndex()).thenReturn(ProvisioningResult.alreadyExists("hirrapp_companies_v1"));
        when(documentProvisioner.provisionIndex()).thenReturn(ProvisioningResult.created("hirrapp_documents_v1"));

        Map<IndexFamily, ProvisioningResult> results = lifecycleManager.provisionAll();

        assertThat(results).hasSize(4);
        assertThat(results.get(IndexFamily.CANDIDATE).success()).isTrue();
        assertThat(results.get(IndexFamily.JOB).success()).isTrue();
        assertThat(results.get(IndexFamily.COMPANY).success()).isTrue();
        assertThat(results.get(IndexFamily.DOCUMENT).success()).isTrue();

        for (IndexFamily family : IndexFamily.values()) {
            assertThat(indexRegistry.get(family).getLifecycleState()).isEqualTo(IndexLifecycleState.ACTIVE);
        }
    }

    @Test
    @DisplayName("Provision Failure: Provisioning error transitions index state to FAILED")
    void testProvisionFamily_failureTransitionsToFailed() {
        when(jobProvisioner.provisionIndex()).thenReturn(ProvisioningResult.error("hirrapp_jobs_v1", "Cluster unreachable"));

        ProvisioningResult result = lifecycleManager.provisionFamily(IndexFamily.JOB);

        assertThat(result.success()).isFalse();
        assertThat(indexRegistry.get(IndexFamily.JOB).getLifecycleState()).isEqualTo(IndexLifecycleState.FAILED);
        assertThat(indexRegistry.get(IndexFamily.JOB).getLastProvisioningMessage()).contains("Cluster unreachable");
    }

    @Test
    @DisplayName("Destructive Guard: Index deletion is rejected by default")
    void testDeleteIndexProtected_rejectedByDefault() {
        assertThatThrownBy(() -> lifecycleManager.deleteIndexProtected(IndexFamily.JOB))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("Destructive index deletion for [JOB] (hirrapp_jobs_v1) is strictly forbidden");

        verifyNoInteractions(mockClient);
    }

    @Test
    @DisplayName("Destructive Override: Permitted deletion calls OpenSearch and transitions state to RETIRED")
    @SuppressWarnings("unchecked")
    void testDeleteIndexProtected_permittedWithOverride() throws IOException {
        indexRegistry.setDestructiveOperationPermitted(true);
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);

        // Transition from PLANNED -> PROVISIONING -> ACTIVE -> RETIRING so transition to RETIRED is legal
        indexRegistry.updateLifecycleState(IndexFamily.JOB, IndexLifecycleState.PROVISIONING, "start");
        indexRegistry.updateLifecycleState(IndexFamily.JOB, IndexLifecycleState.ACTIVE, "active");
        indexRegistry.updateLifecycleState(IndexFamily.JOB, IndexLifecycleState.RETIRING, "retiring");

        lifecycleManager.deleteIndexProtected(IndexFamily.JOB);

        verify(mockIndicesClient, times(1)).delete(any(Function.class));
        assertThat(indexRegistry.get(IndexFamily.JOB).getLifecycleState()).isEqualTo(IndexLifecycleState.RETIRED);
    }

    @Test
    @DisplayName("Target Existence Check: Returns true when index exists on cluster")
    @SuppressWarnings("unchecked")
    void testCheckTargetExists() throws IOException {
        properties.setEnabled(true);
        when(clientProvider.getIfAvailable()).thenReturn(mockClient);
        when(mockIndicesClient.exists(any(Function.class))).thenReturn(new BooleanResponse(true));

        boolean exists = lifecycleManager.checkTargetExists("hirrapp_jobs_read");
        assertThat(exists).isTrue();

        properties.setEnabled(false);
        boolean disabledExists = lifecycleManager.checkTargetExists("hirrapp_jobs_read");
        assertThat(disabledExists).isFalse();
    }
}

