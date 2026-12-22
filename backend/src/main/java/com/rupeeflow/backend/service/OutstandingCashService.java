package com.rupeeflow.backend.service;
import com.rupeeflow.backend.enums.ObligationKind;
import com.rupeeflow.backend.enums.ObligationStatus;
import com.rupeeflow.backend.repository.MoneyObligationRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
@Service
public class OutstandingCashService {
 private final MoneyObligationRepository records;
 public OutstandingCashService(MoneyObligationRepository records){this.records=records;}
 /** Outstanding borrowing is cash received; outstanding lending is cash handed out. */
 public BigDecimal adjustment(long userId){return records.findByUserIdAndStatus(userId,ObligationStatus.PENDING).stream().map(row->row.getKind()==ObligationKind.BORROWED?row.getAmount():row.getAmount().negate()).reduce(BigDecimal.ZERO,BigDecimal::add);}
}
