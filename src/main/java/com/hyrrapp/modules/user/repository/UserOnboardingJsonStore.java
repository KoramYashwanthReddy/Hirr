package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.entity.UserOnboardingProgress;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UserOnboardingJsonStore {
    private final UserRepository users;
    private final UserJsonDocumentMapper mapper;

    public Optional<UserOnboardingProgress> findByUserId(Long userId) {
        return users.findById(userId).flatMap(user -> {
            Map<String, Object> state = user.getOnboardingState();
            if (!state.containsKey("status")) return Optional.empty();
            UserOnboardingProgress progress = mapper.read(state, UserOnboardingProgress.class);
            progress.setUser(user);
            progress.setId(user.getId());
            return Optional.of(progress);
        });
    }

    public boolean existsByUserId(Long userId) {
        return findByUserId(userId).isPresent();
    }

    @Transactional
    public UserOnboardingProgress save(UserOnboardingProgress progress) {
        if (progress.getUser() == null || progress.getUser().getId() == null)
            throw new IllegalArgumentException("Onboarding progress requires a persisted user");
        User user = users.findByIdForUpdate(progress.getUser().getId()).orElseThrow();
        Map<String, Object> state = new HashMap<>(user.getOnboardingState());
        state.putAll(mapper.write(progress));
        user.setOnboardingState(state);
        users.save(user);
        progress.setUser(user);
        return progress;
    }

    @Transactional
    public void deleteByUserId(Long userId) {
        users.findByIdForUpdate(userId).ifPresent(user -> {
            Map<String, Object> state = new HashMap<>(user.getOnboardingState());
            for (String key : java.util.List.of("status", "current_step", "completed_steps", "completed_at", "created_at", "updated_at"))
                state.remove(key);
            user.setOnboardingState(state);
            users.save(user);
        });
    }
}
