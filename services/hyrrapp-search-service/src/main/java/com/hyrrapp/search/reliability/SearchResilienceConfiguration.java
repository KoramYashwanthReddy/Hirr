package com.hyrrapp.search.reliability;

import com.hyrrapp.search.observability.SearchOperationMetrics;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring configuration providing shared resilience primitives (Module 48).
 */
@Configuration
public class SearchResilienceConfiguration {

    @Bean
    public SearchCircuitBreaker openSearchCircuitBreaker(
            SearchResilienceProperties properties,
            SearchFailureClassifier classifier,
            ObjectProvider<SearchOperationMetrics> metricsProvider) {
        return new SearchCircuitBreaker(
                "opensearch",
                properties.getCircuitBreaker(),
                classifier,
                metricsProvider
        );
    }

    @Bean
    public SearchBulkhead openSearchBulkhead(
            SearchResilienceProperties properties,
            ObjectProvider<SearchOperationMetrics> metricsProvider) {
        return new SearchBulkhead(
                "opensearch",
                properties.getBulkhead(),
                metricsProvider
        );
    }
}

