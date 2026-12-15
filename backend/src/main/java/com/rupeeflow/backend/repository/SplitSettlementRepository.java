package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SplitSettlement; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.util.*;
public interface SplitSettlementRepository extends JpaRepository<SplitSettlement,Long>{
 boolean existsByParticipantIdAndAmountAndSettlementDateAndNote(Long participantId,java.math.BigDecimal amount,java.time.LocalDate date,String note);
 boolean existsByParticipantId(Long participantId);
 List<SplitSettlement> findByParticipantIdOrderBySettlementDateDesc(Long participantId);
 @Query("select coalesce(sum(s.amount),0) from SplitSettlement s where s.participant.id=:participantId")
 java.math.BigDecimal sumByParticipant(@Param("participantId")Long participantId);
}
