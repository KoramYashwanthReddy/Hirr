package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UserProfileJsonStore {
    private final UserRepository users;
    private final UserJsonDocumentMapper mapper;

    public Optional<UserProfile> findByUserId(Long userId) {
        return users.findById(userId).flatMap(this::read);
    }

    public List<UserProfile> findByUserIdIn(Collection<Long> userIds) {
        List<UserProfile> result = new ArrayList<>();
        users.findAllById(userIds).forEach(user -> read(user).ifPresent(result::add));
        return result;
    }

    public List<UserProfile> findAll() {
        List<UserProfile> result = new ArrayList<>();
        users.findAll().forEach(user -> read(user).ifPresent(result::add));
        return result;
    }

    public boolean existsByUserId(Long userId) {
        return findByUserId(userId).isPresent();
    }

    @Transactional
    public UserProfile save(UserProfile profile) {
        Long userId = profile.getUserId();
        if (userId == null) throw new IllegalArgumentException("A profile requires a persisted user");
        User user = users.findByIdForUpdate(userId).orElseThrow();
        Map<String, Object> data = new HashMap<>(user.getProfileData());
        data.put("profile", mapper.write(profile));
        user.setProfileData(data);
        user.setUserProfile(profile);
        users.save(user);
        profile.setUser(user);
        return profile;
    }

    @Transactional
    public void deleteByUserId(Long userId) {
        users.findByIdForUpdate(userId).ifPresent(user -> {
            Map<String, Object> data = new HashMap<>(user.getProfileData());
            data.remove("profile");
            user.setProfileData(data);
            user.setUserProfile(null);
            users.save(user);
        });
    }

    @Transactional
    public void delete(UserProfile profile) {
        if (profile.getUserId() != null) deleteByUserId(profile.getUserId());
    }

    private Optional<UserProfile> read(User user) {
        UserProfile profile = mapper.read(user.getProfileData().get("profile"), UserProfile.class);
        if (profile == null) return Optional.empty();
        profile.setUser(user);
        profile.setId(user.getId());
        return Optional.of(profile);
    }
}
