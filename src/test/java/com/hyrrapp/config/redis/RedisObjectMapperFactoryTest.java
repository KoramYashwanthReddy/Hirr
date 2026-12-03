package com.hyrrapp.config.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos.SearchPreferencesDto;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisObjectMapperFactoryTest {

    @Test
    void supportsApprovedCollectionAndJavaTimePayloads() {
        GenericJackson2JsonRedisSerializer serializer = serializer();
        JobDetailDto payload = JobDetailDto.builder().id(42L).title("cache-value")
                .createdAt(LocalDateTime.of(2026, 12, 2, 0, 0)).build();

        Object restored = serializer.deserialize(serializer.serialize(payload));

        assertThat(restored).isInstanceOf(JobDetailDto.class);
        assertThat(((JobDetailDto) restored).getTitle()).isEqualTo(payload.getTitle());
        assertThat(((JobDetailDto) restored).getCreatedAt()).isEqualTo(payload.getCreatedAt());
    }

    @Test
    void rejectsUnapprovedPolymorphicTypes() {
        GenericJackson2JsonRedisSerializer serializer = serializer();
        byte[] unapprovedPayload = "{\"@class\":\"java.io.File\",\"path\":\"ignored\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        assertThatThrownBy(() -> serializer.deserialize(unapprovedPayload))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void malformedPayloadIsRejected() {
        GenericJackson2JsonRedisSerializer serializer = serializer();

        assertThatThrownBy(() -> serializer.deserialize("{not-json".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void approvedCollectionAndNestedDtoRoundTrip() {
        GenericJackson2JsonRedisSerializer serializer = serializer();
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("items", new ArrayList<>(java.util.List.of(
                JobDetailDto.builder().id(7L).title("nested").build())));
        Object restored = serializer.deserialize(serializer.serialize(payload));
        assertThat(restored).isInstanceOf(LinkedHashMap.class);
        Object items = ((LinkedHashMap<?, ?>) restored).get("items");
        assertThat(items).isInstanceOf(ArrayList.class);
        assertThat(((ArrayList<?>) items).get(0)).isInstanceOf(JobDetailDto.class);
    }

    @Test
    void nestedUnapprovedApplicationTypeIsRejected() {
        byte[] payload = ("{\"@class\":\"java.util.LinkedHashMap\",\"item\":{\"@class\":"
                + "\"com.hyrrapp.config.redis.RedisConfig\"}}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertThatThrownBy(() -> serializer().deserialize(payload)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void unknownTypeIsRejected() {
        byte[] payload = "{\"@class\":\"com.hyrrapp.modules.jobs.dto.MissingDto\"}"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertThatThrownBy(() -> serializer().deserialize(payload)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void rejectsUnapprovedJavaCollectionElement() {
        byte[] payload = ("{\"@class\":\"java.util.ArrayList\",\"@items\":["
                + "{\"@class\":\"java.io.File\",\"path\":\"ignored\"}]}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);

        assertThatThrownBy(() -> serializer().deserialize(payload)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void rejectsUnexpectedSubclassInApprovedCollection() {
        byte[] payload = ("{\"@class\":\"java.util.ArrayList\",\"@items\":["
                + "{\"@class\":\"java.lang.Runtime\"}]}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);

        assertThatThrownBy(() -> serializer().deserialize(payload)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void supportsExplicitImmutableCollectionContractsWithoutTrustingJavaUtilBroadly() {
        List<String> immutable = List.of("cache", "contract");
        Object restored = serializer().deserialize(serializer().serialize(immutable));

        assertThat(restored).isEqualTo(immutable);
    }

    @Test
    void supportsProductionCollectionShapesWithoutBroadJavaUtilTrust() {
        GenericJackson2JsonRedisSerializer serializer = serializer();
        List<Object> values = List.of(
                List.of("immutable"),
                Collections.unmodifiableList(new ArrayList<>(List.of("unmodifiable"))),
                Set.of("set"),
                Collections.unmodifiableSet(Set.of("unmodifiable-set")),
                Map.of("key", "value"),
                Collections.unmodifiableMap(Map.of("unmodifiable-key", "unmodifiable-value"))
        );

        Object restored = serializer.deserialize(serializer.serialize(values));

        assertThat(restored).isEqualTo(values);
    }

    @Test
    void rejectsApplicationDtoOutsideTheExplicitCacheContractRegistry() {
        byte[] payload = ("{\"@class\":\"com.hyrrapp.modules.auth.dto.TrustedDeviceDto\"}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);

        assertThatThrownBy(() -> serializer().deserialize(payload)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void supportsEveryActiveGenericRedisValueContract() {
        GenericJackson2JsonRedisSerializer serializer = serializer();
        JobSearchFilterSummaryDto filters = JobSearchFilterSummaryDto.builder()
                .totalActiveJobs(3)
                .topSkills(List.of(JobSearchFilterSummaryDto.FacetCountDto.builder().name("Redis").count(2).build()))
                .build();
        SearchPreferencesDto preferences = SearchPreferencesDto.builder()
                .userId(9L)
                .preferredSkills(List.of("Java", "Redis"))
                .createdAt(LocalDateTime.of(2026, 12, 2, 12, 0))
                .build();

        Object restoredFilters = serializer.deserialize(serializer.serialize(filters));
        Object restoredPreferences = serializer.deserialize(serializer.serialize(preferences));

        assertThat(restoredFilters).isInstanceOf(JobSearchFilterSummaryDto.class);
        assertThat(((JobSearchFilterSummaryDto) restoredFilters).getTopSkills().getFirst().getName()).isEqualTo("Redis");
        assertThat(restoredPreferences).isInstanceOf(SearchPreferencesDto.class);
        assertThat(((SearchPreferencesDto) restoredPreferences).getPreferredSkills()).containsExactly("Java", "Redis");
    }

    private GenericJackson2JsonRedisSerializer serializer() {
        return new GenericJackson2JsonRedisSerializer(RedisObjectMapperFactory.create(new ObjectMapper()));
    }

}
