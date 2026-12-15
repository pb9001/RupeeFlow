package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.Budget; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.time.LocalDate; import java.util.*;
public interface BudgetRepository extends JpaRepository<Budget,Long>{
 List<Budget> findByUserIdOrderByStartDateDesc(Long userId); Optional<Budget> findByIdAndUserId(Long id,Long userId);
 List<Budget> findByStartDateLessThanEqualAndEndDateGreaterThanEqual(LocalDate start,LocalDate end);
 @EntityGraph(attributePaths={"category"})
 @Query("select b from Budget b where b.user.id=:uid and b.startDate<=:to and b.endDate>=:from")
 List<Budget> findOverlapping(@Param("uid")Long uid,@Param("from")LocalDate from,@Param("to")LocalDate to);
}
