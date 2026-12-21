package com.rupeeflow.backend.repository;
import jakarta.persistence.LockModeType;

import com.rupeeflow.backend.entity.EmailOperationLock;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface EmailOperationLockRepository extends JpaRepository<EmailOperationLock,String> {
 @Modifying
 @Query(value="INSERT INTO email_operation_locks(email_normalized,created_at) VALUES (:email,CURRENT_TIMESTAMP) ON DUPLICATE KEY UPDATE email_normalized=email_normalized",nativeQuery=true)
 int ensure(@Param("email") String email);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select l from EmailOperationLock l where l.emailNormalized=:email")
 EmailOperationLock lock(@Param("email") String email);
}
