package com.kalyancomputers.portal.auth;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Returns 0 if the token was already used, also when two requests use it at the same moment. */
    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.id = :id and t.revokedAt is null")
    int markUsed(Long id, Instant now);

    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.familyId = :familyId and t.revokedAt is null")
    int revokeLogin(String familyId, Instant now);

    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.userId = :userId and t.revokedAt is null")
    int revokeAllLogins(Long userId, Instant now);

    /** Older rows are still needed to recognise a used token. */
    @Modifying
    @Query("delete from RefreshToken t where t.userId = :userId and t.loginExpiresAt < :now")
    int deleteEndedLogins(Long userId, Instant now);

    @Query("""
            select count(t) > 0 from RefreshToken t
            where t.familyId = :familyId and t.userId = :userId and t.revokedAt is null and t.expiresAt > :now""")
    boolean isLoginActive(String familyId, Long userId, Instant now);
}
