package com.rupeeflow.backend.dto.response;
import com.rupeeflow.backend.enums.*; import java.math.BigDecimal; import java.time.*; import java.util.*;
public class AdvancedDtos {
 public record BudgetResponse(Long id,String name,BigDecimal limitAmount,LocalDate startDate,LocalDate endDate,Long categoryId,Integer warningPercentage,BigDecimal spent,BigDecimal remaining,Integer usagePercent){}
 public record GoalResponse(Long id,String name,String description,BigDecimal targetAmount,LocalDate targetDate,GoalStatus status,BigDecimal contributed,BigDecimal remaining,BigDecimal progressPercent,Integer daysRemaining,Integer overdueDays,BigDecimal suggestedDailyContribution){}
 public record ContributionResponse(Long id,BigDecimal amount,LocalDate contributionDate,String note){}
 public record ChallengeResponse(Long id,String name,ChallengeType type,LocalDate startDate,int durationDays,BigDecimal targetAmount,ChallengeStatus status,BigDecimal totalPlanned,BigDecimal saved,BigDecimal remaining,BigDecimal progressPercent,int completedDays,int missedDays,int remainingDays,BigDecimal todayPlannedAmount,BigDecimal outstandingPlannedAmount,BigDecimal suggestedCatchUpAmount){}
 public record ChallengeEntryResponse(Long id,int dayNumber,LocalDate scheduledDate,LocalDate savingDate,BigDecimal plannedAmount,BigDecimal savedAmount,BigDecimal outstandingPlannedAmount,ChallengeEntryState state,LocalDateTime completedAt){}
 public record AllowanceResponse(BigDecimal allowance,BigDecimal remainingBudget,BigDecimal currentCashBalance,BigDecimal currentAllocatedSavings,BigDecimal currentAvailableCash,BigDecimal periodSavingsContributions,int remainingDays,AllowanceConstraint limitingConstraint,Map<String,Object> breakdown){}
 public record SettlementResponse(Long id,Long splitId,Long participantId,Long transactionId,BigDecimal amount,LocalDate settlementDate,BigDecimal remaining){}
 public record BillResponse(Long id,String name,BigDecimal amount,BillFrequency frequency,LocalDate nextDueDate,int reminderDays,boolean active,Long categoryId,BillDueStatus dueStatus,int daysUntilDue,int daysOverdue){}
 public record BillPaymentResponse(Long id,LocalDate dueDate,LocalDate transactionDate,BigDecimal amount,LocalDateTime recordedAt,Long transactionId){}
 public record SplitResponse(Long id,String title,BigDecimal totalAmount,BigDecimal ownerShare,SplitType splitType,LocalDate expenseDate,List<ParticipantResponse> participants){}
 public record ParticipantResponse(Long id,String participantName,BigDecimal shareAmount,BigDecimal paid,BigDecimal pending){}
 public record NotificationResponse(Long id,String title,String message,NotificationType type,boolean read,LocalDateTime createdAt,String link){}
}
