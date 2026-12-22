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
 List<MoneyObligation> findByUserIdAndStatusAndDueDateLessThanEqual(Long userId, ObligationStatus status, java.time.LocalDate date);
 Optional<MoneyObligation> findByIdAndUserId(Long id,Long userId);
 List<MoneyObligation> findByUserIdAndKindOrderByDueDateAscIdDesc(Long userId, ObligationKind kind);
}
