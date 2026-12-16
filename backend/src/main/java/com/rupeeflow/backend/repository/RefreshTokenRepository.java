package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.RefreshToken; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface RefreshTokenRepository extends JpaRepository<RefreshToken,Long>{ @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) Optional<RefreshToken> findByTokenHash(String tokenHash);
 @org.springframework.data.jpa.repository.Query("select t.user.id from RefreshToken t where t.tokenHash=:hash")
 Optional<Long> ownerOf(String hash);
 @org.springframework.data.jpa.repository.Query("select u from RefreshToken t join t.user u where t.id=:session and u.id=:owner and t.revokedAt is null and t.expiresAt > :now and u.status=com.rupeeflow.backend.enums.AccountStatus.ACTIVE")
 Optional<com.rupeeflow.backend.entity.User> activePrincipal(Long session, Long owner, java.time.LocalDateTime now);
 @org.springframework.data.jpa.repository.Modifying
 @org.springframework.data.jpa.repository.Query("update RefreshToken t set t.revokedAt=:now where t.user.id=:owner and t.revokedAt is null")
 int revokeAll(Long owner, java.time.LocalDateTime now);
 @org.springframework.data.jpa.repository.Modifying
 @org.springframework.data.jpa.repository.Query("update RefreshToken t set t.revokedAt=:now where t.id=:session and t.user.id=:owner and t.revokedAt is null")
 int revokeSession(Long session,Long owner,java.time.LocalDateTime now);
 List<RefreshToken> findByUserIdAndRevokedAtIsNull(Long userId); }
