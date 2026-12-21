package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.User; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface UserRepository extends JpaRepository<User,Long>{
 // Resolve lock identity without caching a stale User before the email lock.
 @org.springframework.data.jpa.repository.Query("select u.emailNormalized from User u where u.id=:id")
 Optional<String> findNormalizedEmailById(Long id);
 Optional<User> findByEmailNormalizedAndRole(String emailNormalized, com.rupeeflow.backend.enums.Role role);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select u from User u where u.emailNormalized=:emailNormalized and u.role=:role")
 Optional<User> lockByEmailAndRole(String emailNormalized, com.rupeeflow.backend.enums.Role role);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select u from User u where u.emailNormalized=:emailNormalized")
 java.util.List<User> lockByNormalizedEmail(String emailNormalized);
 @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select u from User u where u.id=:id")
 Optional<User> lockById(Long id);
 boolean existsByEmailNormalizedAndRole(String emailNormalized, com.rupeeflow.backend.enums.Role role); }
