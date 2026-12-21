package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.PasswordResetToken; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken,Long>{
 @org.springframework.data.jpa.repository.Modifying
 @org.springframework.data.jpa.repository.Query("update PasswordResetToken t set t.usedAt=:now where t.user.id=:userId and t.usedAt is null")
 int invalidateOutstanding(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);
 @org.springframework.data.jpa.repository.Query("select t.user.id from PasswordResetToken t where t.tokenHash=:tokenHash")
 Optional<Long> findOwnerIdByTokenHash(String tokenHash);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select t from PasswordResetToken t join fetch t.user where t.tokenHash=:tokenHash")
 Optional<PasswordResetToken> lockByTokenHash(String tokenHash);
}
