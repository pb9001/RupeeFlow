package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SplitParticipant; import org.springframework.data.jpa.repository.JpaRepository; import org.springframework.data.jpa.repository.Lock; import org.springframework.data.jpa.repository.Query; import org.springframework.data.repository.query.Param; import java.util.*;
public interface SplitParticipantRepository extends JpaRepository<SplitParticipant,Long>{
 List<SplitParticipant> findBySplitExpenseId(Long splitExpenseId);
 @Query("select p from SplitParticipant p where p.splitExpense.id in :splitIds order by p.id")
 List<SplitParticipant> findBySplitExpenseIds(@Param("splitIds")Collection<Long> splitIds);
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 Optional<SplitParticipant> findByIdAndSplitExpenseId(Long id,Long splitExpenseId);
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @Query("select p from SplitParticipant p where p.splitExpense.id=:splitId order by p.id")
 List<SplitParticipant> lockAllBySplitExpenseId(@Param("splitId")Long splitId);
}
