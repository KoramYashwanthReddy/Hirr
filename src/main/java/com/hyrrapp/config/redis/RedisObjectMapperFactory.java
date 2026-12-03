package com.hyrrapp.config.redis;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.databind.jsontype.PolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Creates the ObjectMapper used only for Redis values.
 *
 * <p>The application mapper deliberately remains untouched.  Redis payloads
 * need type metadata for the existing generic cache API, but that metadata is
 * accepted only for HirrApp cache DTOs and the JDK collection/time types that
 * can legally contain them.</p>
 */
final class RedisObjectMapperFactory {

    private RedisObjectMapperFactory() {
    }

    static ObjectMapper create(ObjectMapper applicationObjectMapper) {
        PolymorphicTypeValidator validator = BasicPolymorphicTypeValidator.builder()
                // These are the only application values currently written through
                // the generic RedisTemplate/Spring Cache serializers.  Keeping an
                // explicit registry prevents a newly-added DTO (or an arbitrary
                // application class) from becoming deserializable by accident.
                .allowIfSubType("com.hyrrapp.modules.jobs.dto.JobDetailDto")
                .allowIfSubType("com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto")
                .allowIfSubType("com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto$FacetCountDto")
                .allowIfSubType("com.hyrrapp.modules.search.personalization.dto.SearchPreferencesDtos$SearchPreferencesDto")
                .allowIfSubType("com.hyrrapp.common.api.PageResponse")
                .allowIfSubType("java.lang.String")
                .allowIfSubType("java.lang.Boolean")
                .allowIfSubType("java.lang.Byte")
                .allowIfSubType("java.lang.Short")
                .allowIfSubType("java.lang.Integer")
                .allowIfSubType("java.lang.Long")
                .allowIfSubType("java.lang.Float")
                .allowIfSubType("java.lang.Double")
                .allowIfSubType("java.math.BigDecimal")
                .allowIfSubType("java.util.UUID")
                .allowIfSubType("java.time.Instant")
                .allowIfSubType("java.time.LocalDate")
                .allowIfSubType("java.time.LocalDateTime")
                .allowIfSubType("java.time.OffsetDateTime")
                .allowIfSubType("java.time.ZonedDateTime")
                .allowIfSubType("java.time.Duration")
                // Concrete, data-only collection implementations used by cache
                // DTOs. Do not replace this list with a java.util package rule:
                // polymorphic values must never select arbitrary JDK types.
                .allowIfSubType("java.util.ArrayList")
                .allowIfSubType("java.util.LinkedList")
                .allowIfSubType("java.util.HashMap")
                .allowIfSubType("java.util.LinkedHashMap")
                .allowIfSubType("java.util.HashSet")
                .allowIfSubType("java.util.LinkedHashSet")
                .allowIfSubType("java.util.ImmutableCollections$List12")
                .allowIfSubType("java.util.ImmutableCollections$ListN")
                .allowIfSubType("java.util.ImmutableCollections$Set12")
                .allowIfSubType("java.util.ImmutableCollections$SetN")
                .allowIfSubType("java.util.ImmutableCollections$Map1")
                .allowIfSubType("java.util.ImmutableCollections$MapN")
                .allowIfSubType("java.util.Collections$UnmodifiableCollection")
                .allowIfSubType("java.util.Collections$UnmodifiableList")
                .allowIfSubType("java.util.Collections$UnmodifiableRandomAccessList")
                .allowIfSubType("java.util.Collections$UnmodifiableSet")
                .allowIfSubType("java.util.Collections$UnmodifiableMap")
                .build();

        ObjectMapper redisObjectMapper = applicationObjectMapper.copy();
        redisObjectMapper.registerModule(new JavaTimeModule());
        redisObjectMapper.activateDefaultTyping(
                validator,
                // Wrapper arrays work for both object and collection roots.
                // EVERYTHING is required because JDK immutable collections are
                // final runtime types; the validator still decides every type.
                ObjectMapper.DefaultTyping.EVERYTHING,
                JsonTypeInfo.As.WRAPPER_ARRAY
        );
        return redisObjectMapper;
    }
}
