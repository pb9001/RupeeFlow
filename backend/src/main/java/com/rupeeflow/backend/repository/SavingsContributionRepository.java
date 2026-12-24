package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SavingsContribution; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.time.LocalDate; import java.util.*;
public interface SavingsContributionRepository extends JpaRepository<SavingsContribution,Long>{
 List<SavingsContribution> findByGoalIdOrderByContributionDateDesc(Long goalId);
 Optional<SavingsContribution> findByIdAndGoalId(Long id,Long goalId);
 @Query("select coalesce(sum(c.amount),0) from SavingsContribution c where c.goal.id=:goalId")
 java.math.BigDecimal sumByGoal(@Param("goalId")Long goalId);
 @Query("select c.goal.id,coalesce(sum(c.amount),0) from SavingsContribution c where c.goal.id in :goalIds group by c.goal.id")
 List<Object[]> sumByGoalIds(@Param("goalIds")Collection<Long> goalIds);
 @Query("select coalesce(sum(c.amount),0) from SavingsContribution c where c.goal.user.id=:uid and c.contributionDate<=:through")
 java.math.BigDecimal sumByUserThroughDate(@Param("uid")Long uid,@Param("through")LocalDate through);
 @Query("select coalesce(sum(c.amount),0) from SavingsContribution c where c.goal.user.id=:uid and c.contributionDate between :from and :to")
 java.math.BigDecimal sumByUserBetweenDates(@Param("uid")Long uid,@Param("from")LocalDate from,@Param("to")LocalDate to);
}
