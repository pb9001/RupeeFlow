package com.rupeeflow.backend.repository;
import com.rupeeflow.backend.entity.Transaction; import com.rupeeflow.backend.enums.TransactionType; import org.springframework.data.jpa.repository.*; import org.springframework.data.domain.*; import org.springframework.data.repository.query.Param; import java.time.LocalDate; import java.util.*;
public interface TransactionRepository extends JpaRepository<Transaction,Long>{
 @EntityGraph(attributePaths={"category","incomeSource"})
 Optional<Transaction> findByIdAndUserId(Long id,Long userId);
 Page<Transaction> findByUserIdOrderByTransactionDateDescCreatedAtDesc(Long userId,Pageable pageable);
 @Query("select t from Transaction t where t.user.id=:uid and (:type is null or t.type=:type) and (:categoryId is null or t.category.id=:categoryId) and (:from is null or t.transactionDate>=:from) and (:to is null or t.transactionDate<=:to) and (:search is null or lower(t.description) like lower(concat('%',:search,'%')))")
 @EntityGraph(attributePaths={"category","incomeSource"})
 Page<Transaction> search(@Param("uid")Long uid,@Param("type")TransactionType type,@Param("categoryId")Long categoryId,@Param("from")LocalDate from,@Param("to")LocalDate to,@Param("search")String search,Pageable pageable);
 @Query("select coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.type=:type and t.transactionDate between :from and :to")
 java.math.BigDecimal sumByType(@Param("uid")Long uid,@Param("type")TransactionType type,@Param("from")LocalDate from,@Param("to")LocalDate to);
 @Query("select t.type,coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.transactionDate between :from and :to group by t.type")
 List<Object[]> sumByTypeBetweenDates(@Param("uid")Long uid,@Param("from")LocalDate from,@Param("to")LocalDate to);
 @Query("select t.type,coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.transactionDate<=:through group by t.type")
 List<Object[]> sumByTypeThroughDate(@Param("uid")Long uid,@Param("through")LocalDate through);
 @Query("select coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.type=:type and t.transactionDate<=:through")
 java.math.BigDecimal sumByTypeThroughDate(@Param("uid")Long uid,@Param("type")TransactionType type,@Param("through")LocalDate through);
 @EntityGraph(attributePaths={"category","incomeSource"})
 List<Transaction> findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(Long userId);
 @Query("select t.category.id,t.category.name,coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.type='EXPENSE' and t.transactionDate between :from and :to group by t.category.id,t.category.name")
 List<Object[]> spendingByCategory(@Param("uid")Long uid,@Param("from")LocalDate from,@Param("to")LocalDate to);
 @Query("select coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.type=:type and (:categoryId is null or t.category.id=:categoryId) and t.transactionDate between :from and :to")
 java.math.BigDecimal sumByScope(@Param("uid")Long uid,@Param("type")TransactionType type,@Param("categoryId")Long categoryId,@Param("from")LocalDate from,@Param("to")LocalDate to);
 @Query("select t.incomeSource.id,coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.type=:type and t.incomeSource is not null and t.transactionDate between :from and :to group by t.incomeSource.id")
 List<Object[]> sumByIncomeSource(@Param("uid")Long uid,@Param("type")TransactionType type,@Param("from")LocalDate from,@Param("to")LocalDate to);
 @Query("select coalesce(sum(t.amount),0) from Transaction t where t.user.id=:uid and t.type=:type and t.incomeSource is null and t.transactionDate between :from and :to")
 java.math.BigDecimal sumUnassignedByType(@Param("uid")Long uid,@Param("type")TransactionType type,@Param("from")LocalDate from,@Param("to")LocalDate to);
}
