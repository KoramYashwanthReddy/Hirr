package com.hyrrapp.search.retrieval;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.opensearch.client.opensearch.core.search.HitsMetadata;
import org.opensearch.client.opensearch.core.search.TotalHits;
import org.opensearch.client.opensearch.core.search.TotalHitsRelation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 20 — OpenSearch Full-Text Retrieval API Integration Tests")
class OpenSearchRetrievalApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private OpenSearchMultiFieldRetrievalEngine retrievalEngine;

    @Autowired
    private ObjectMapper objectMapper;

    private OpenSearchClient mockOpenSearchClient;
    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        mockOpenSearchClient = mock(OpenSearchClient.class);
        retrievalEngine.setClientOverride(mockOpenSearchClient);
    }

    @AfterEach
    void tearDown() {
        retrievalEngine.setClientOverride(null);
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(signingKey)
                .compact();
    }

    @Test
    @DisplayName("POST /api/v1/search executes OpenSearch multi-field retrieval for JOB and tenant-scoped DOCUMENT domains")
    @SuppressWarnings("unchecked")
    void testPostUnifiedSearch_OpenSearchMultiFieldJobAndDocumentRetrieval() throws Exception {
        SearchDocumentEnvelope jobDoc = SearchDocumentEnvelope.builder()
                .id("job:801")
                .entityType(SearchEntityType.JOB)
                .sourceId(801L)
                .companyId(10L)
                .title("Principal C++ & OpenSearch Engineer")
                .visibility(SearchVisibility.PUBLIC)
                .sourceUpdatedAt(LocalDateTime.now())
                .attributes(Map.of(
                        "companyName", "Apex Cloud",
                        "location", "Bengaluru",
                        "workMode", "REMOTE",
                        "skills", List.of("C++", "OpenSearch", "Java")
                ))
                .build();

        SearchDocumentEnvelope recDoc = SearchDocumentEnvelope.builder()
                .id("document:901")
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(901L)
                .companyId(10L)
                .title("OpenSearch Architecture Specification")
                .visibility(SearchVisibility.COMPANY_INTERNAL)
                .sourceUpdatedAt(LocalDateTime.now())
                .attributes(Map.of(
                        "documentCategory", "SPECIFICATION",
                        "originalFilename", "opensearch-spec.pdf",
                        "mimeType", "application/pdf",
                        "fileSize", 204800L,
                        "verificationStatus", "VERIFIED",
                        "isActive", true,
                        "fileChecksum", "sha256-secret-never-exposed"
                ))
                .build();

        SearchResponse<SearchDocumentEnvelope> jobResponse = mock(SearchResponse.class);
        when(jobResponse.timedOut()).thenReturn(false);
        when(jobResponse.hits()).thenReturn(HitsMetadata.of(hm -> hm
                .total(TotalHits.of(th -> th.value(1L).relation(TotalHitsRelation.Eq)))
                .hits(List.of(Hit.of(h -> h.index("hirrapp_jobs_v1").id("job:801").score(9.2).source(jobDoc))))
        ));

        SearchResponse<SearchDocumentEnvelope> docResponse = mock(SearchResponse.class);
        when(docResponse.timedOut()).thenReturn(false);
        when(docResponse.hits()).thenReturn(HitsMetadata.of(hm -> hm
                .total(TotalHits.of(th -> th.value(1L).relation(TotalHitsRelation.Eq)))
                .hits(List.of(Hit.of(h -> h.index("hirrapp_documents_v1").id("document:901").score(8.4).source(recDoc))))
        ));

        when(mockOpenSearchClient.search(any(SearchRequest.class), eq(SearchDocumentEnvelope.class)))
                .thenAnswer(invocation -> {
                    SearchRequest sr = invocation.getArgument(0);
                    if (sr.index().contains("hirrapp_jobs_read")) {
                        return jobResponse;
                    }
                    if (sr.index().contains("hirrapp_documents_read")) {
                        return docResponse;
                    }
                    throw new IllegalStateException("Unexpected index alias: " + sr.index());
                });

        String recruiterToken = generateToken(301L, "recruiter@apex.com", "RECRUITER", 10L);
        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("OpenSearch C++")
                .entityTypes(List.of("job", "document"))
                .page(0)
                .size(10)
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.categories.jobs.total").value(1))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id").value(801))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].title").value("Principal C++ & OpenSearch Engineer"))
                .andExpect(jsonPath("$.data.categories.documents.total").value(1))
                .andExpect(jsonPath("$.data.categories.documents.items[0].id").value(901))
                .andExpect(jsonPath("$.data.categories.documents.items[0].title").value("OpenSearch Architecture Specification"))
                .andExpect(jsonPath("$.data.categories.documents.items[0].fileChecksum").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/v1/search returns HTTP 503 SEARCH_EXECUTION_UNAVAILABLE when OpenSearch times out (never fabricates empty 200 OK)")
    void testPostUnifiedSearch_OpenSearchTimeoutReturns503() throws Exception {
        when(mockOpenSearchClient.search(any(SearchRequest.class), eq(SearchDocumentEnvelope.class)))
                .thenThrow(new SocketTimeoutException("OpenSearch socket read timed out"));

        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("OpenSearch")
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("SEARCH_EXECUTION_UNAVAILABLE"));
    }
}

