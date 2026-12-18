package com.hyrrapp.modules.auth.repository;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.failedAuthCount = case when u.lockedUntil is not null and u.lockedUntil <= :now then 1 else u.failedAuthCount + 1 end, " +
            "u.lockedUntil = case when (case when u.lockedUntil is not null and u.lockedUntil <= :now then 1 else u.failedAuthCount + 1 end) >= 5 " +
            "then :lockUntil when u.lockedUntil is not null and u.lockedUntil <= :now then null else u.lockedUntil end " +
            "where u.id = :userId")
    int recordFailedAuthentication(@Param("userId") Long userId,
                                   @Param("now") java.time.LocalDateTime now,
                                   @Param("lockUntil") java.time.LocalDateTime lockUntil);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.failedAuthCount = 0, u.lockedUntil = null, " +
            "u.lastAuthenticatedAt = :authenticatedAt where u.id = :userId")
    int recordSuccessfulAuthentication(@Param("userId") Long userId,
                                       @Param("authenticatedAt") java.time.LocalDateTime authenticatedAt);

    @Modifying
    @Query("update User u set u.credentialVersion = u.credentialVersion + 1 where u.id = :userId")
    int incrementCredentialVersion(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<User> findByEmail(String email);

    Optional<User> findFirstByRole(Role role);

    java.util.List<User> findAllByRole(Role role);

    Optional<User> findByNameIgnoreCase(String name);

    java.util.List<User> findByPhone(String phone);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByRole(Role role);

    long countByRole(Role role);

    long countByRoleAndActive(Role role, boolean active);

    long countByActive(boolean active);

    Page<User> findByRole(Role role, Pageable pageable);

    Page<User> findByRoleIn(java.util.Collection<Role> roles, Pageable pageable);

    Page<User> findByRoleInAndActiveTrue(java.util.Collection<Role> roles, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.role IN :roles AND (LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<User> searchAdminsByRoles(@org.springframework.data.repository.query.Param("roles") java.util.Collection<Role> roles, @org.springframework.data.repository.query.Param("query") String query, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.role IN :roles AND u.active = true AND (LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<User> searchActiveAdminsByRoles(@org.springframework.data.repository.query.Param("roles") java.util.Collection<Role> roles, @org.springframework.data.repository.query.Param("query") String query, Pageable pageable);

    Page<User> findByRoleAndEmailContainingIgnoreCaseOrRoleAndNameContainingIgnoreCase(Role role1, String email, Role role2, String name, Pageable pageable);

    Page<User> findByEmailContainingIgnoreCaseOrNameContainingIgnoreCase(String email, String name, Pageable pageable);

    Page<User> findByActiveTrue(Pageable pageable);

    Page<User> findByActiveTrueAndEmailContainingIgnoreCaseOrActiveTrueAndNameContainingIgnoreCase(String email, String name, Pageable pageable);

    Page<User> findByActiveFalse(Pageable pageable);

    Page<User> findByActiveFalseAndEmailContainingIgnoreCaseOrActiveFalseAndNameContainingIgnoreCase(String email, String name, Pageable pageable);

    long countByDeletedFalse();

    long countByDeletedTrue();

    long countByDeletedFalseAndActiveTrue();

    long countByDeletedFalseAndActiveFalse();

    Page<User> findByDeletedFalse(Pageable pageable);

    Page<User> findByDeletedTrue(Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE (:query = '' OR " +
            "LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(u.firstName, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(u.lastName, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(CAST(u.role AS string)) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY u.id ASC")
    java.util.List<User> searchGlobal(@org.springframework.data.repository.query.Param("query") String query, Pageable pageable);

    Page<User> findByDeletedFalseAndActiveFalse(Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.deleted = false AND (LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<User> searchNonDeletedUsers(@org.springframework.data.repository.query.Param("query") String query, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.deleted = false AND u.active = false AND (LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<User> searchSuspendedUsers(@org.springframework.data.repository.query.Param("query") String query, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.deleted = true AND (LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<User> searchDeletedUsers(@org.springframework.data.repository.query.Param("query") String query, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE (u.deleted = false OR u.deleted IS NULL) AND u.active = true AND u.role IN :roles")
    java.util.List<User> findEligibleRecommendationUsers(@org.springframework.data.repository.query.Param("roles") java.util.Collection<Role> roles);
}
