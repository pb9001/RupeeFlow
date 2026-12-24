package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.MoneyObligation;
import com.rupeeflow.backend.enums.ObligationKind;
import com.rupeeflow.backend.enums.ObligationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface MoneyObligationRepository extends JpaRepository<MoneyObligation,Long> {
 List<MoneyObligation> findByUserIdOrderByDueDateAscIdDesc(Long userId);
 List<MoneyObligation> findByUserIdAndStatus(Long userId,ObligationStatus status);
 @org.springframework.data.jpa.repository.Query("select coalesce(sum(case when m.kind=com.rupeeflow.backend.enums.ObligationKind.BORROWED then m.amount else -m.amount end),0) from MoneyObligation m where m.user.id=:uid and m.status=com.rupeeflow.backend.enums.ObligationStatus.PENDING")
 java.math.BigDecimal sumPendingCashAdjustment(@org.springframework.data.repository.query.Param("uid")Long userId);
 List<MoneyObligation> findByUserIdAndStatusAndDueDateLessThanEqual(Long userId, ObligationStatus status, java.time.LocalDate date);
 Optional<MoneyObligation> findByIdAndUserId(Long id,Long userId);
 List<MoneyObligation> findByUserIdAndKindOrderByDueDateAscIdDesc(Long userId, ObligationKind kind);
}
