package com.hyrrapp.modules.user.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.entity.OnboardingStatus;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserOnboardingProgress;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserStatus;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserJsonStoresTest {
    @Mock private UserRepository users;
    private User user;
    private UserJsonDocumentMapper mapper;

    @BeforeEach
    void setUp() {
        user = User.builder().id(1L).email("alex@example.com").firstName("Alex").lastName("Morgan").build();
        mapper = new UserJsonDocumentMapper(new ObjectMapper().findAndRegisterModules());
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(users.save(any(User.class))).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void profileRoundTripPreservesOtherProfileSections() {
        user.setProfileData(new HashMap<>(Map.of("experience", Map.of("experience_level", "STUDENT"))));
        UserProfileJsonStore store = new UserProfileJsonStore(users, mapper);
        store.save(UserProfile.builder().user(user).firstName("Alex").lastName("Morgan")
                .country("India").state("Karnataka").city("Bengaluru")
                .currentStatus(UserStatus.LOOKING_FOR_JOB).build());

        assertThat(user.getProfileData()).containsKey("experience");
        assertThat(store.findByUserId(1L).orElseThrow().getCurrentStatus()).isEqualTo(UserStatus.LOOKING_FOR_JOB);
    }

    @Test
    void jobPreferenceRoundTripPreservesCollections() {
        UserJobPreferencesJsonStore store = new UserJobPreferencesJsonStore(users, mapper);
        store.save(UserJobPreference.builder().user(user).jobCategory("Engineering")
                .desiredJobTitles(Set.of("Backend Engineer")).workModes(Set.of("REMOTE"))
                .preferredLocations(Set.of("Bengaluru")).employmentTypes(Set.of("FULL_TIME")).build());

        assertThat(store.findByUserId(1L).orElseThrow().getDesiredJobTitles()).containsExactly("Backend Engineer");
        assertThat(user.getPreferences().get("workModes")).isEqualTo(List.of("REMOTE"));
    }

    @Test
    void onboardingStatePreservesRegistrationDraft() {
        user.setOnboardingState(new HashMap<>(Map.of("registrationDraft", Map.of("currentStep", 2))));
        UserOnboardingJsonStore store = new UserOnboardingJsonStore(users, mapper);
        store.save(UserOnboardingProgress.builder().user(user).status(OnboardingStatus.IN_PROGRESS)
                .currentStep(3).completedSteps("ABOUT_YOU,EXPERIENCE").build());

        assertThat(user.getOnboardingState()).containsKey("registrationDraft");
        assertThat(store.findByUserId(1L).orElseThrow().getCurrentStep()).isEqualTo(3);
    }
}
