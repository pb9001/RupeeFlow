package com.rupeeflow.backend.dto.response;
import com.rupeeflow.backend.enums.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
public record MoneyObligationResponse(Long id,ObligationKind kind,String personName,BigDecimal amount,
 LocalDate eventDate,LocalDate dueDate,String note,ObligationStatus status,boolean reminderActive,
 boolean overdue,LocalDateTime settledAt) {}
