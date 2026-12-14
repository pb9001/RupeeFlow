package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.RecurringBill; import org.springframework.data.jpa.repository.JpaRepository; import java.time.LocalDate; import java.util.*;
public interface RecurringBillRepository extends JpaRepository<RecurringBill,Long>{ List<RecurringBill> findByUserIdOrderByNextDueDateAsc(Long userId); Optional<RecurringBill> findByIdAndUserId(Long id,Long userId); List<RecurringBill> findByActiveTrueAndNextDueDateLessThanEqual(LocalDate date);  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @org.springframework.data.jpa.repository.Query("select b from RecurringBill b where b.id=:id and b.user.id=:owner")
 Optional<RecurringBill> lockForPayment(Long id, Long owner);
}
