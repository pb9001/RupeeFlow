package com.rupeeflow.backend.dto.request;
import com.rupeeflow.backend.enums.*; import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.time.LocalDate; import java.util.List;
import jakarta.validation.Valid;
public class AdvancedDtos {
 public record BudgetRequest(@NotBlank @Size(max=100)String name,@NotNull@DecimalMin("0.01")@Digits(integer=13,fraction=2) BigDecimal limitAmount,@NotNull LocalDate startDate,@NotNull LocalDate endDate,Long categoryId,@Min(1)@Max(100)int warningPercentage){}
 public record GoalRequest(@NotBlank @Size(max=100)String name,String description,@NotNull@DecimalMin("0.01")@Digits(integer=13,fraction=2) BigDecimal targetAmount,LocalDate targetDate,GoalStatus status){}
 public record ContributionRequest(@NotNull@DecimalMin("0.01")@Digits(integer=13,fraction=2) BigDecimal amount,@NotNull LocalDate contributionDate,@Size(max=255)String note){}
 public record ChallengeScheduleDayRequest(@Min(1)int dayNumber,@NotNull@DecimalMin("0.00")@Digits(integer=13,fraction=2)BigDecimal plannedAmount){}
 public record ChallengeRequest(@NotBlank @Size(max=100)String name,@NotNull ChallengeType challengeType,@NotNull LocalDate startDate,@Min(1)@Max(365)int durationDays,@DecimalMin("0.00")@Digits(integer=13,fraction=2)BigDecimal baseAmount,@DecimalMin("0.00")@Digits(integer=13,fraction=2)BigDecimal stepAmount,@NotNull@DecimalMin("0.01")@Digits(integer=13,fraction=2) BigDecimal targetAmount,@Size(max=365)List<@Valid ChallengeScheduleDayRequest> customSchedule){}
 public record ChallengeEntryRequest(@Min(1)int dayNumber,@NotNull LocalDate savingDate,@NotNull@DecimalMin("0.00")@Digits(integer=13,fraction=2)BigDecimal savedAmount){}
 public record BillRequest(@NotBlank @Size(max=100)String name,@NotNull Long categoryId,@NotNull@DecimalMin("0.01")@Digits(integer=13,fraction=2) BigDecimal amount,@NotNull BillFrequency frequency,@NotNull LocalDate nextDueDate,@Min(0)@Max(60)Integer reminderDays,@NotNull Boolean active){public BillRequest { if(reminderDays==null)reminderDays=0; }}
 public record BillPaymentRequest(@NotNull LocalDate dueDate){}
 public record SplitParticipantRequest(@NotBlank @Size(max=100)String participantName,@DecimalMin("0")@Digits(integer=13,fraction=2) BigDecimal shareAmount){}
 public record SplitRequest(@NotBlank @Size(max=100)String title,@NotNull@DecimalMin("0.01")@Digits(integer=13,fraction=2) BigDecimal totalAmount,@DecimalMin("0")@Digits(integer=13,fraction=2) BigDecimal ownerShare,@NotNull SplitType splitType,@NotNull LocalDate expenseDate,@NotNull Long categoryId,@NotEmpty List<@jakarta.validation.Valid SplitParticipantRequest> participants){}
 public record SettlementRequest(@NotNull@DecimalMin("0.01")@Digits(integer=13,fraction=2) BigDecimal amount,@NotNull LocalDate settlementDate,@Size(max=255)String note){}
 public record StatusRequest(@NotNull ChallengeStatus status){}
}
