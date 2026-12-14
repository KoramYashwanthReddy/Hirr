package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class UserJobPreferencesJsonStore {
    private final UserRepository users;
    private final UserJsonDocumentMapper mapper;

    public Optional<UserJobPreference> findByUserId(Long userId) {
        return users.findById(userId).flatMap(this::read);
    }

    public List<UserJobPreference> findByUserIdIn(Collection<Long> userIds) {
        List<UserJobPreference> result = new ArrayList<>();
        users.findAllById(userIds).forEach(user -> read(user).ifPresent(result::add));
        return result;
    }

    public boolean existsByUserId(Long userId) {
        return findByUserId(userId).isPresent();
    }

    @Transactional
    public UserJobPreference save(UserJobPreference preference) {
        if (preference.getUser() == null || preference.getUser().getId() == null)
            throw new IllegalArgumentException("Job preferences require a persisted user");
        User user = users.findByIdForUpdate(preference.getUser().getId()).orElseThrow();
        Map<String, Object> data = new HashMap<>(user.getPreferences());
        data.put("job", mapper.write(preference, "desiredJobTitles", "workModes", "preferredLocations", "employmentTypes"));
        data.put("desiredJobTitles", new ArrayList<>(preference.getDesiredJobTitles()));
        data.put("workModes", new ArrayList<>(preference.getWorkModes()));
        data.put("preferredLocations", new ArrayList<>(preference.getPreferredLocations()));
        data.put("employmentTypes", new ArrayList<>(preference.getEmploymentTypes()));
        user.setPreferences(data);
        users.save(user);
        preference.setUser(user);
        return preference;
    }

    @Transactional
    public void deleteByUserId(Long userId) {
        users.findByIdForUpdate(userId).ifPresent(user -> {
            Map<String, Object> data = new HashMap<>(user.getPreferences());
            for (String key : List.of("job", "desiredJobTitles", "workModes", "preferredLocations", "employmentTypes"))
                data.remove(key);
            user.setPreferences(data);
            users.save(user);
        });
    }

    @Transactional
    public void delete(UserJobPreference preference) {
        if (preference.getUser() != null) deleteByUserId(preference.getUser().getId());
    }

    private Optional<UserJobPreference> read(User user) {
        Map<String, Object> data = user.getPreferences();
        UserJobPreference preference = mapper.read(data.get("job"), UserJobPreference.class);
        if (preference == null) return Optional.empty();
        preference.setUser(user);
        preference.setId(user.getId());
        preference.setDesiredJobTitles(strings(data.get("desiredJobTitles")));
        preference.setWorkModes(strings(data.get("workModes")));
        preference.setPreferredLocations(strings(data.get("preferredLocations")));
        preference.setEmploymentTypes(strings(data.get("employmentTypes")));
        return Optional.of(preference);
    }

    private HashSet<String> strings(Object value) {
        HashSet<String> result = new HashSet<>();
        if (value instanceof Collection<?> collection)
            collection.forEach(item -> { if (item != null) result.add(String.valueOf(item)); });
        return result;
    }
}
