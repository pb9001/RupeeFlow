package com.rupeeflow.backend.dto.request;
import com.rupeeflow.backend.enums.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal; import java.time.LocalDate;
public class CoreDtos {
 public record UpdateUserRequest(@NotBlank @Size(max=100) String fullName,@NotBlank @Email @Size(max=255) String email){}
 public record ProfileRequest(@NotNull Occupation occupation,@Size(max=100) String customOccupation,@Size(min=3,max=3) String currency,@NotNull Boolean onboardingCompleted){}
 public record IncomeSourceRequest(@NotBlank @Size(max=100) String sourceName,@DecimalMin("0") BigDecimal expectedAmount,@NotNull IncomeFrequency frequency,@NotNull Boolean primary,@NotNull Boolean active){}
 public record CategoryRequest(@NotBlank @Size(max=100) String name,@NotNull TransactionType type,@Size(max=50) String icon,@Pattern(regexp="^#[0-9A-Fa-f]{6}$",message="Color must be hex format") String color,@NotNull Boolean active){}
 public record TransactionRequest(@NotNull TransactionType type,@NotNull @DecimalMin(value="0.01",inclusive=true) @Digits(integer=13,fraction=2) BigDecimal amount,@NotNull Long categoryId,Long incomeSourceId,@Size(max=255) String description,@NotNull LocalDate transactionDate){}
}
