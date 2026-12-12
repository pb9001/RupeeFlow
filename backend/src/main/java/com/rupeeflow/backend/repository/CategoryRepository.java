package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.Category; import com.rupeeflow.backend.enums.TransactionType; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface CategoryRepository extends JpaRepository<Category,Long>{
 List<Category> findByActiveTrueAndUserIdIsNull();
 List<Category> findByActiveTrueAndUserId(Long userId);
 Optional<Category> findByIdAndActiveTrue(Long id);
 @org.springframework.data.jpa.repository.Query("""
   select count(c) > 0 from Category c
   where (c.user.id = :userId or c.user is null) and c.type = :type
     and lower(c.name) = lower(:name) and (:excludedId is null or c.id <> :excludedId)
   """)
 boolean hasNameConflict(Long userId, TransactionType type, String name, Long excludedId);
}
