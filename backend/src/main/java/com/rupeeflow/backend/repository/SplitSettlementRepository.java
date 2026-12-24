package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SplitSettlement; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.util.*;
public interface SplitSettlementRepository extends JpaRepository<SplitSettlement,Long>{
 boolean existsByParticipantIdAndAmountAndSettlementDateAndNote(Long participantId,java.math.BigDecimal amount,java.time.LocalDate date,String note);
 // A locking read sees history committed while deletion waited for the participant lock.
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 Optional<SplitSettlement> findFirstByParticipantIdOrderByIdAsc(Long participantId);
 List<SplitSettlement> findByParticipantIdOrderBySettlementDateDesc(Long participantId);
 @Query("select coalesce(sum(s.amount),0) from SplitSettlement s where s.participant.id=:participantId")
 java.math.BigDecimal sumByParticipant(@Param("participantId")Long participantId);
 @Query("select s.participant.id,coalesce(sum(s.amount),0) from SplitSettlement s where s.participant.id in :participantIds group by s.participant.id")
 List<Object[]> sumByParticipantIds(@Param("participantIds")Collection<Long> participantIds);
}
