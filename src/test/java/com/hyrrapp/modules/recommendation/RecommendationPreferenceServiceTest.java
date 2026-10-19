package com.hyrrapp.modules.recommendation;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.RecommendationPreferenceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 05: Recommendation Preference Service Tests")
class RecommendationPreferenceServiceTest {

    @Mock
    private UserRecommendationPreferenceRepository preferenceRepository;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private RecommendationPreferenceServiceImpl preferenceService;

    private UserPrincipal regularUser;
    private UserPrincipal adminUser;

    @BeforeEach
    void setUp() {
        lenient().when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        preferenceService = new RecommendationPreferenceServiceImpl(
                preferenceRepository,
                securityValidator,
                cacheInvalidationServiceProvider
        );

        regularUser = UserPrincipal.builder()
                .id(101L)
                .email("user101@example.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        adminUser = UserPrincipal.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .role(Role.ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
    }

    @Test
    @DisplayName("Should return default preferences when no database row exists for user")
    void shouldReturnDefaultPreferencesWhenNoDatabaseRow() {
        when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.empty());

        RecommendationPreferencesDto preferences = preferenceService.getPreferences(regularUser);

        assertNotNull(preferences);
        assertEquals("BALANCED", preferences.getDiscoveryPace());
        assertFalse(preferences.getIncludeRemoteOutsideCountry());
        assertTrue(preferences.getNotifyOnHighConfidenceMatch());
        assertEquals(70, preferences.getMinMatchScoreThreshold());
        verify(securityValidator).assertUserNotAdmin(regularUser);
    }

    @Test
    @DisplayName("Should return saved preferences when database row exists")
    void shouldReturnSavedPreferences() {
        UserRecommendationPreference entity = UserRecommendationPreference.builder()
                .id(1L)
                .userId(101L)
                .discoveryPace("STRICT")
                .includeRemoteOutsideCountry(true)
                .notifyOnHighConfidenceMatch(false)
                .minMatchScoreThreshold(85)
                .preferredJobTypes("FULL_TIME,CONTRACT")
                .preferredLocations("San Francisco,Remote")
                .excludedCategories("COMPANIES")
                .build();

        when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.of(entity));

        RecommendationPreferencesDto preferences = preferenceService.getPreferences(regularUser);

        assertNotNull(preferences);
        assertEquals("STRICT", preferences.getDiscoveryPace());
        assertTrue(preferences.getIncludeRemoteOutsideCountry());
        assertFalse(preferences.getNotifyOnHighConfidenceMatch());
        assertEquals(85, preferences.getMinMatchScoreThreshold());
        assertEquals(List.of("FULL_TIME", "CONTRACT"), preferences.getPreferredJobTypes());
        assertEquals(List.of("San Francisco", "Remote"), preferences.getPreferredLocations());
        assertEquals(List.of("COMPANIES"), preferences.getExcludedCategories());
    }

    @Test
    @DisplayName("Should update preferences and invalidate user cache")
    void shouldUpdatePreferencesAndInvalidateCache() {
        RecommendationPreferencesDto updateDto = RecommendationPreferencesDto.builder()
                .discoveryPace("EXPLORATORY")
                .includeRemoteOutsideCountry(true)
                .notifyOnHighConfidenceMatch(true)
                .minMatchScoreThreshold(65)
                .preferredJobTypes(List.of("PART_TIME", "INTERNSHIP"))
                .preferredLocations(List.of("New York"))
                .excludedCategories(List.of("PEOPLE"))
                .build();

        when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.empty());
        when(preferenceRepository.save(any(UserRecommendationPreference.class))).thenAnswer(i -> i.getArgument(0));

        RecommendationPreferencesDto result = preferenceService.updatePreferences(regularUser, updateDto);

        assertNotNull(result);
        assertEquals("EXPLORATORY", result.getDiscoveryPace());
        assertTrue(result.getIncludeRemoteOutsideCountry());
        assertEquals(65, result.getMinMatchScoreThreshold());
        assertEquals(List.of("PART_TIME", "INTERNSHIP"), result.getPreferredJobTypes());
        verify(preferenceRepository).save(any(UserRecommendationPreference.class));
        verify(cacheInvalidationService).invalidateUserDashboard(101L);
    }

    @Test
    @DisplayName("Should reset preferences by deleting custom row and clearing cache")
    void shouldResetPreferences() {
        UserRecommendationPreference entity = UserRecommendationPreference.builder()
                .id(10L)
                .userId(101L)
                .build();

        when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.of(entity));

        preferenceService.resetPreferences(regularUser);

        verify(preferenceRepository).delete(entity);
        verify(cacheInvalidationService).invalidateUserDashboard(101L);
    }

    @Test
    @DisplayName("Should patch preferences selectively while keeping existing values")
    void shouldPatchPreferencesSelectively() {
        UserRecommendationPreference existing = UserRecommendationPreference.builder()
                .id(1L)
                .userId(101L)
                .discoveryPace("BALANCED")
                .includeRemoteOutsideCountry(false)
                .notifyOnHighConfidenceMatch(true)
                .minMatchScoreThreshold(70)
                .preferredJobTypes("FULL_TIME")
                .preferredLocations("San Francisco")
                .excludedCategories("PEOPLE")
                .build();

        when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.of(existing));
        when(preferenceRepository.save(any(UserRecommendationPreference.class))).thenAnswer(i -> i.getArgument(0));

        RecommendationPreferencesDto patchDto = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(85)
                .includeRemoteOutsideCountry(true)
                .build();

        RecommendationPreferencesDto result = preferenceService.patchPreferences(regularUser, patchDto);

        assertNotNull(result);
        assertEquals(85, result.getMinMatchScoreThreshold());
        assertTrue(result.getIncludeRemoteOutsideCountry());
        // Preserved untouched fields:
        assertEquals("BALANCED", result.getDiscoveryPace());
        assertTrue(result.getNotifyOnHighConfidenceMatch());
        assertEquals(List.of("FULL_TIME"), result.getPreferredJobTypes());
        assertEquals(List.of("San Francisco"), result.getPreferredLocations());
        assertEquals(List.of("PEOPLE"), result.getExcludedCategories());

        verify(preferenceRepository).save(any(UserRecommendationPreference.class));
        verify(cacheInvalidationService).invalidateUserDashboard(101L);
    }

    @Test
    @DisplayName("Should synchronize enabledCategories and excludedCategories on patch")
    void shouldSyncEnabledCategoriesOnPatch() {
        UserRecommendationPreference existing = UserRecommendationPreference.builder()
                .id(1L)
                .userId(101L)
                .discoveryPace("BALANCED")
                .minMatchScoreThreshold(70)
                .build();

        when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.of(existing));
        when(preferenceRepository.save(any(UserRecommendationPreference.class))).thenAnswer(i -> i.getArgument(0));

        // User enables only JOBS and SKILLS
        RecommendationPreferencesDto patchDto = RecommendationPreferencesDto.builder()
                .enabledCategories(List.of("JOBS", "SKILLS"))
                .build();

        RecommendationPreferencesDto result = preferenceService.patchPreferences(regularUser, patchDto);

        assertNotNull(result);
        assertTrue(result.getEnabledCategories().contains("JOBS"));
        assertTrue(result.getEnabledCategories().contains("SKILLS"));
        assertFalse(result.getEnabledCategories().contains("PEOPLE"));
        assertTrue(result.getExcludedCategories().contains("PEOPLE"));
        assertTrue(result.getExcludedCategories().contains("COMPANIES"));
    }

    @Test
    @DisplayName("Should return documented enterprise default preferences")
    void shouldReturnDocumentedDefaultPreferences() {
        RecommendationPreferencesDto defaults = preferenceService.getDefaultPreferences();

        assertNotNull(defaults);
        assertEquals("BALANCED", defaults.getDiscoveryPace());
        assertEquals(70, defaults.getMinMatchScoreThreshold());
        assertFalse(defaults.getIncludeRemoteOutsideCountry());
        assertTrue(defaults.getNotifyOnHighConfidenceMatch());
        assertNotNull(defaults.getEnabledCategories());
        assertFalse(defaults.getEnabledCategories().isEmpty());
    }

    @Test
    @DisplayName("Should return all supported recommendation categories")
    void shouldReturnSupportedCategories() {
        List<String> categories = preferenceService.getSupportedCategories();

        assertNotNull(categories);
        assertTrue(categories.contains("JOBS"));
        assertTrue(categories.contains("COMPANIES"));
        assertTrue(categories.contains("PEOPLE"));
        assertTrue(categories.contains("SKILLS"));
        assertTrue(categories.contains("CAREER_GROWTH"));
        assertTrue(categories.contains("SIMILAR_JOBS"));
    }

    @Test
    @DisplayName("Should reject invalid category in update")
    void shouldRejectInvalidCategory() {
        RecommendationPreferencesDto badDto = RecommendationPreferencesDto.builder()
                .discoveryPace("BALANCED")
                .minMatchScoreThreshold(70)
                .enabledCategories(List.of("NON_EXISTENT_CATEGORY"))
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                preferenceService.updatePreferences(regularUser, badDto));
    }

    @Test
    @DisplayName("Should reject invalid discovery pace")
    void shouldRejectInvalidDiscoveryPace() {
        RecommendationPreferencesDto badDto = RecommendationPreferencesDto.builder()
                .discoveryPace("SUPER_LIGHTNING")
                .minMatchScoreThreshold(70)
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                preferenceService.updatePreferences(regularUser, badDto));
    }

    @Test
    @DisplayName("Should reject out-of-range match score threshold")
    void shouldRejectOutOfRangeThreshold() {
        RecommendationPreferencesDto tooLow = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(30)
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                preferenceService.updatePreferences(regularUser, tooLow));

        RecommendationPreferencesDto tooHigh = RecommendationPreferencesDto.builder()
                .minMatchScoreThreshold(99)
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                preferenceService.updatePreferences(regularUser, tooHigh));
    }

    @Test
    @DisplayName("Should reset preferences when no existing row without failure")
    void shouldResetPreferencesWhenNoExistingRow() {
        when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> preferenceService.resetPreferences(regularUser));

        verify(preferenceRepository, never()).delete(any());
        verify(cacheInvalidationService).invalidateUserDashboard(101L);
    }

    @Test
    @DisplayName("Should forbid ADMIN from accessing recommendation preferences")
    void shouldForbidAdminRole() {
        doThrow(new AccessDeniedException("Administrative accounts are excluded"))
                .when(securityValidator).assertUserNotAdmin(adminUser);

        assertThrows(AccessDeniedException.class, () ->
                preferenceService.getPreferences(adminUser));

        assertThrows(AccessDeniedException.class, () ->
                preferenceService.updatePreferences(adminUser, RecommendationPreferencesDto.builder().build()));

        assertThrows(AccessDeniedException.class, () ->
                preferenceService.patchPreferences(adminUser, RecommendationPreferencesDto.builder().build()));
    }
}

