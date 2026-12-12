package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.SplitExpense; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface SplitExpenseRepository extends JpaRepository<SplitExpense,Long>{ List<SplitExpense> findByUserIdOrderByExpenseDateDesc(Long userId); Optional<SplitExpense> findByIdAndUserId(Long id,Long userId); Optional<SplitExpense> findByTransactionId(Long transactionId); }
