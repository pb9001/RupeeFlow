package com.rupeeflow.backend.dto.request;
import com.rupeeflow.backend.enums.ObligationKind;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
public record MoneyObligationRequest(@NotNull ObligationKind kind,@NotBlank @Size(max=100) String personName,
 @NotNull @DecimalMin("0.01") @Digits(integer=13,fraction=2) BigDecimal amount,
 @NotNull LocalDate eventDate,@NotNull LocalDate dueDate,@Size(max=500) String note) {}
