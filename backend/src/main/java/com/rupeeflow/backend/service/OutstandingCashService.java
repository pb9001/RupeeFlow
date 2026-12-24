package com.rupeeflow.backend.service;
import com.rupeeflow.backend.repository.MoneyObligationRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
@Service
public class OutstandingCashService {
 private final MoneyObligationRepository records;
 public OutstandingCashService(MoneyObligationRepository records){this.records=records;}
 /** Outstanding borrowing is cash received; outstanding lending is cash handed out. */
 public BigDecimal adjustment(long userId){BigDecimal value=records.sumPendingCashAdjustment(userId);return value==null?BigDecimal.ZERO:value;}
}
