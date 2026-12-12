package com.rupeeflow.backend.dto.response;
import com.rupeeflow.backend.enums.*; import java.math.BigDecimal; import java.time.*;
public class CoreDtos {
 public record UserResponse(Long id,String fullName,String email,String role,String status){}
 public record ProfileResponse(Long id,Occupation occupation,String customOccupation,String currency,boolean onboardingCompleted){}
 public record IncomeSourceResponse(Long id,String sourceName,BigDecimal expectedAmount,IncomeFrequency frequency,boolean primary,boolean active){}
 public record CategoryResponse(Long id,String name,TransactionType type,String icon,String color,boolean active,boolean systemDefault){}
 public record TransactionResponse(Long id,TransactionType type,BigDecimal amount,Long categoryId,String categoryName,Long incomeSourceId,String incomeSourceName,String description,LocalDate transactionDate){}
 public record DashboardSummary(BigDecimal totalIncome,BigDecimal totalExpenses,BigDecimal cashBalance,BigDecimal allocatedSavings,BigDecimal availableSpendingBalance){}
 public record SpendingBreakdown(Long categoryId,String categoryName,BigDecimal amount){}
}
