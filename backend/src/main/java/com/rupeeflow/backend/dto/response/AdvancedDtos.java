package com.rupeeflow.backend.dto.response;
import com.rupeeflow.backend.enums.*; import java.math.BigDecimal; import java.time.*; import java.util.*;
public class AdvancedDtos {
 public record BudgetResponse(Long id,String name,BigDecimal limitAmount,LocalDate startDate,LocalDate endDate,Long categoryId,Integer warningPercentage,BigDecimal spent,BigDecimal remaining,Integer usagePercent){}
 public record GoalResponse(Long id,String name,String description,BigDecimal targetAmount,LocalDate targetDate,GoalStatus status,BigDecimal contributed,BigDecimal remaining){}
 public record ContributionResponse(Long id,BigDecimal amount,LocalDate contributionDate,String note){}
 public record ChallengeResponse(Long id,String name,ChallengeType type,LocalDate startDate,int durationDays,BigDecimal targetAmount,ChallengeStatus status,BigDecimal saved,BigDecimal remaining){}
 public record ChallengeEntryResponse(Long id,int dayNumber,LocalDate savingDate,BigDecimal plannedAmount,BigDecimal savedAmount,LocalDateTime completedAt){}
 public record AllowanceResponse(BigDecimal allowance,BigDecimal remainingBudget,BigDecimal availableCash,BigDecimal savingsAllocation,int remainingDays,Map<String,Object> breakdown){}
 public record SettlementResponse(Long id,Long splitId,Long participantId,Long transactionId,BigDecimal amount,LocalDate settlementDate,BigDecimal remaining){}
 public record BillResponse(Long id,String name,BigDecimal amount,BillFrequency frequency,LocalDate nextDueDate,int reminderDays,boolean active){}
 public record SplitResponse(Long id,String title,BigDecimal totalAmount,BigDecimal ownerShare,SplitType splitType,LocalDate expenseDate,List<ParticipantResponse> participants){}
 public record ParticipantResponse(Long id,String participantName,BigDecimal shareAmount,BigDecimal paid,BigDecimal pending){}
 public record NotificationResponse(Long id,String title,String message,NotificationType type,boolean read,LocalDateTime createdAt){}
}
