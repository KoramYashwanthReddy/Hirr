package com.hyrrapp.social;

import com.hyrrapp.social.entity.Block;
import com.hyrrapp.social.entity.Follow;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

public class SocialServiceArchitectureTest {

    @Test
    @DisplayName("Verify Follow entity has no cross-service JPA relationships (ManyToOne, OneToMany, ManyToMany, JoinColumn)")
    void verifyFollowEntityDecoupled() {
        Field[] fields = Follow.class.getDeclaredFields();
        for (Field field : fields) {
            assertThat(field.isAnnotationPresent(ManyToOne.class))
                    .withFailMessage("Follow entity must not contain ManyToOne relationship on field: " + field.getName())
                    .isFalse();
            assertThat(field.isAnnotationPresent(OneToMany.class))
                    .withFailMessage("Follow entity must not contain OneToMany relationship on field: " + field.getName())
                    .isFalse();
            assertThat(field.isAnnotationPresent(ManyToMany.class))
                    .withFailMessage("Follow entity must not contain ManyToMany relationship on field: " + field.getName())
                    .isFalse();
            assertThat(field.isAnnotationPresent(JoinColumn.class))
                    .withFailMessage("Follow entity must not contain JoinColumn annotation on field: " + field.getName())
                    .isFalse();
        }
    }

    @Test
    @DisplayName("Verify Block entity has no cross-service JPA relationships (ManyToOne, OneToMany, ManyToMany, JoinColumn)")
    void verifyBlockEntityDecoupled() {
        Field[] fields = Block.class.getDeclaredFields();
        for (Field field : fields) {
            assertThat(field.isAnnotationPresent(ManyToOne.class))
                    .withFailMessage("Block entity must not contain ManyToOne relationship on field: " + field.getName())
                    .isFalse();
            assertThat(field.isAnnotationPresent(OneToMany.class))
                    .withFailMessage("Block entity must not contain OneToMany relationship on field: " + field.getName())
                    .isFalse();
            assertThat(field.isAnnotationPresent(ManyToMany.class))
                    .withFailMessage("Block entity must not contain ManyToMany relationship on field: " + field.getName())
                    .isFalse();
            assertThat(field.isAnnotationPresent(JoinColumn.class))
                    .withFailMessage("Block entity must not contain JoinColumn annotation on field: " + field.getName())
                    .isFalse();
        }
    }

    @Test
    @DisplayName("Verify Follow entity uses scalar followerId and targetId")
    void verifyFollowScalarFields() {
        boolean hasFollowerId = Arrays.stream(Follow.class.getDeclaredFields())
                .anyMatch(f -> f.getName().equals("followerId") && f.getType().equals(Long.class));
        boolean hasTargetId = Arrays.stream(Follow.class.getDeclaredFields())
                .anyMatch(f -> f.getName().equals("targetId") && f.getType().equals(Long.class));

        assertThat(hasFollowerId).isTrue();
        assertThat(hasTargetId).isTrue();
    }

    @Test
    @DisplayName("Verify Block entity uses scalar blockerId and blockedId")
    void verifyBlockScalarFields() {
        boolean hasBlockerId = Arrays.stream(Block.class.getDeclaredFields())
                .anyMatch(f -> f.getName().equals("blockerId") && f.getType().equals(Long.class));
        boolean hasBlockedId = Arrays.stream(Block.class.getDeclaredFields())
                .anyMatch(f -> f.getName().equals("blockedId") && f.getType().equals(Long.class));

        assertThat(hasBlockerId).isTrue();
        assertThat(hasBlockedId).isTrue();
    }
}
