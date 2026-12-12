package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.Notification; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface NotificationRepository extends JpaRepository<Notification,Long>{
 List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);
 Optional<Notification> findByIdAndUserId(Long id,Long userId);
 Optional<Notification> findByUserIdAndDeduplicationKey(Long userId,String deduplicationKey);
 List<Notification> findByUserIdAndReadFalse(Long userId);
}
