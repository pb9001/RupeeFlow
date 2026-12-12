package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.RefreshToken; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface RefreshTokenRepository extends JpaRepository<RefreshToken,Long>{ @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) Optional<RefreshToken> findByTokenHash(String tokenHash); List<RefreshToken> findByUserIdAndRevokedAtIsNull(Long userId); }
