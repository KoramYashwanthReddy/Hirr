package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.entity.UserExperienceProfile;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UserExperienceJsonStore {
    private final UserRepository users;
    private final UserJsonDocumentMapper mapper;

    public Optional<UserExperienceProfile> findByUserId(Long userId) {
        return users.findById(userId).flatMap(this::read);
    }

    public boolean existsByUserId(Long userId) {
        return findByUserId(userId).isPresent();
    }

    @Transactional
    public UserExperienceProfile save(UserExperienceProfile profile) {
        if (profile.getUser() == null || profile.getUser().getId() == null)
            throw new IllegalArgumentException("An experience profile requires a persisted user");
        User user = users.findByIdForUpdate(profile.getUser().getId()).orElseThrow();
        Map<String, Object> data = new HashMap<>(user.getProfileData());
        data.put("experience", mapper.write(profile));
        user.setProfileData(data);
        users.save(user);
        profile.setUser(user);
        return profile;
    }

    @Transactional
    public void deleteByUserId(Long userId) {
        users.findByIdForUpdate(userId).ifPresent(user -> {
            Map<String, Object> data = new HashMap<>(user.getProfileData());
            data.remove("experience");
            user.setProfileData(data);
            users.save(user);
        });
    }

    private Optional<UserExperienceProfile> read(User user) {
        UserExperienceProfile profile = mapper.read(user.getProfileData().get("experience"), UserExperienceProfile.class);
        if (profile == null) return Optional.empty();
        profile.setUser(user);
        profile.setId(user.getId());
        return Optional.of(profile);
    }
}
