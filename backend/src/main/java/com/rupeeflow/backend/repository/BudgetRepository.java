package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.Budget; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.time.LocalDate; import java.util.*;
public interface BudgetRepository extends JpaRepository<Budget,Long>{
 List<Budget> findByUserIdOrderByStartDateDesc(Long userId); Optional<Budget> findByIdAndUserId(Long id,Long userId);
 @Query("select b.id,coalesce(sum(t.amount),0) from Budget b left join Transaction t on t.user.id=b.user.id and t.type=com.rupeeflow.backend.enums.TransactionType.EXPENSE and t.transactionDate>=b.startDate and t.transactionDate<=b.endDate and t.transactionDate<=:today and (b.category is null or t.category.id=b.category.id) where b.user.id=:uid and b.startDate<=:today group by b.id")
 List<Object[]> sumSpentByBudget(@Param("uid")Long userId,@Param("today")LocalDate today);
 List<Budget> findByStartDateLessThanEqualAndEndDateGreaterThanEqual(LocalDate start,LocalDate end);
 @EntityGraph(attributePaths={"category"})
 @Query("select b from Budget b where b.user.id=:uid and b.startDate<=:to and b.endDate>=:from")
 List<Budget> findOverlapping(@Param("uid")Long uid,@Param("from")LocalDate from,@Param("to")LocalDate to);
}
