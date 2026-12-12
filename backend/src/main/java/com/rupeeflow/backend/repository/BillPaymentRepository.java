package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.BillPayment; import org.springframework.data.jpa.repository.JpaRepository; import java.time.LocalDate; import java.util.*;
public interface BillPaymentRepository extends JpaRepository<BillPayment,Long>{ List<BillPayment> findByBillIdOrderByDueDateDesc(Long billId); Optional<BillPayment> findByBillIdAndDueDate(Long billId,LocalDate dueDate); Optional<BillPayment> findByTransactionId(Long transactionId); }
