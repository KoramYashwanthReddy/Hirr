package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.entity.UserCareerGoal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class UserCareerGoalsJsonStore {
    private final UserRepository users;

    public List<UserCareerGoal> findByUserId(Long userId) {
        return users.findById(userId).map(this::goals).orElseGet(List::of);
    }

    public List<UserCareerGoal> findByUserIdIn(Collection<Long> userIds) {
        List<UserCareerGoal> result = new ArrayList<>();
        users.findAllById(userIds).forEach(user -> result.addAll(goals(user)));
        return result;
    }

    public boolean existsByUserIdAndGoalIgnoreCase(Long userId, String goal) {
        return findByUserId(userId).stream().anyMatch(candidate -> candidate.getGoal().equalsIgnoreCase(goal));
    }

    @Transactional
    public UserCareerGoal save(UserCareerGoal goal) {
        if (goal.getUser() == null || goal.getUser().getId() == null)
            throw new IllegalArgumentException("Career goals require a persisted user");
        User user = users.findByIdForUpdate(goal.getUser().getId()).orElseThrow();
        Map<String, Object> data = new HashMap<>(user.getProfileData());
        List<String> current = new ArrayList<>();
        Object raw = data.get("careerGoals");
        if (raw instanceof Collection<?> collection)
            collection.forEach(item -> { if (item != null) current.add(String.valueOf(item)); });
        if (current.stream().noneMatch(existing -> existing.equalsIgnoreCase(goal.getGoal()))) current.add(goal.getGoal());
        data.put("careerGoals", current);
        user.setProfileData(data);
        users.save(user);
        goal.setUser(user);
        return goal;
    }

    @Transactional
    public List<UserCareerGoal> saveAll(Collection<UserCareerGoal> goals) {
        List<UserCareerGoal> saved = new ArrayList<>();
        goals.forEach(goal -> saved.add(save(goal)));
        return saved;
    }

    @Transactional
    public void deleteByUserId(Long userId) {
        users.findByIdForUpdate(userId).ifPresent(user -> {
            Map<String, Object> data = new HashMap<>(user.getProfileData());
            data.remove("careerGoals");
            user.setProfileData(data);
            users.save(user);
        });
    }

    @Transactional
    public void deleteAll(Collection<UserCareerGoal> goals) {
        goals.stream().map(UserCareerGoal::getUser).filter(java.util.Objects::nonNull)
                .map(User::getId).distinct().forEach(this::deleteByUserId);
    }

    private List<UserCareerGoal> goals(User user) {
        Object raw = user.getProfileData().get("careerGoals");
        if (!(raw instanceof Collection<?> collection)) return List.of();
        List<UserCareerGoal> result = new ArrayList<>();
        for (Object value : collection) if (value != null)
            result.add(UserCareerGoal.builder().user(user).goal(String.valueOf(value)).build());
        return result;
    }
}
