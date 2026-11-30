package com.careeriq.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByMobileNumber(String mobileNumber);

    @Query("SELECT u FROM User u WHERE LOWER(u.email) = LOWER(:identifier) OR u.mobileNumber = :identifier")
    Optional<User> findByIdentifier(@Param("identifier") String identifier);

    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByMobileNumber(String mobileNumber);

    Optional<User> findByResetPasswordToken(String resetPasswordToken);

    Optional<User> findByAuthProviderAndProviderId(String authProvider, String providerId);

    Optional<User> findByEmailAndAuthProvider(String email, String authProvider);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE User u SET u.password = :password, u.resetPasswordToken = NULL, u.resetTokenExpiry = NULL, u.otpHash = NULL, u.otpExpiry = NULL, u.otpAttempts = 0, u.updatedAt = :updatedAt WHERE u.id = :id")
    int updatePasswordAndClearResetToken(@Param("id") Long id, @Param("password") String password, @Param("updatedAt") OffsetDateTime updatedAt);
}
