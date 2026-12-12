package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.PasswordResetToken; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken,Long>{ @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) Optional<PasswordResetToken> findByTokenHash(String tokenHash); }
