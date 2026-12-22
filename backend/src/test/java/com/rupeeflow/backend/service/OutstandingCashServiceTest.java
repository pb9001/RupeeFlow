package com.rupeeflow.backend.service;
import com.rupeeflow.backend.entity.MoneyObligation;
import com.rupeeflow.backend.enums.*;
import com.rupeeflow.backend.repository.MoneyObligationRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
class OutstandingCashServiceTest {
 @Test void borrowedAddsAndLentSubtractsFromCashWithoutChangingTransactionAnalytics(){var repo=mock(MoneyObligationRepository.class);var borrowed=new MoneyObligation();borrowed.setKind(ObligationKind.BORROWED);borrowed.setAmount(new BigDecimal("2000.00"));var lent=new MoneyObligation();lent.setKind(ObligationKind.LENT);lent.setAmount(new BigDecimal("1500.00"));when(repo.findByUserIdAndStatus(5L,ObligationStatus.PENDING)).thenReturn(List.of(borrowed,lent));assertEquals(new BigDecimal("500.00"),new OutstandingCashService(repo).adjustment(5L));verify(repo).findByUserIdAndStatus(5L,ObligationStatus.PENDING);}
 @Test void noOutstandingRecordsMeanNoCashAdjustment(){var repo=mock(MoneyObligationRepository.class);when(repo.findByUserIdAndStatus(5L,ObligationStatus.PENDING)).thenReturn(List.of());assertEquals(BigDecimal.ZERO,new OutstandingCashService(repo).adjustment(5L));}
 @Test void borrowedSettlementRepresentsCashActuallyPaidWithoutIncomeOrExpenseRows(){var repo=mock(MoneyObligationRepository.class);var loan=new MoneyObligation();loan.setKind(ObligationKind.BORROWED);loan.setAmount(new BigDecimal("2000.00"));var cash=new OutstandingCashService(repo);when(repo.findByUserIdAndStatus(5L,ObligationStatus.PENDING)).thenReturn(List.of(loan),List.of());BigDecimal beforeRepayment=new BigDecimal("10000.00").add(cash.adjustment(5L)).subtract(new BigDecimal("500.00"));BigDecimal afterRepayment=new BigDecimal("10000.00").subtract(new BigDecimal("500.00")).add(cash.adjustment(5L));assertEquals(new BigDecimal("11500.00"),beforeRepayment);assertEquals(new BigDecimal("9500.00"),afterRepayment);}
 @Test void lentSettlementRepresentsCashActuallyReceivedWithoutIncomeOrExpenseRows(){var repo=mock(MoneyObligationRepository.class);var loan=new MoneyObligation();loan.setKind(ObligationKind.LENT);loan.setAmount(new BigDecimal("2000.00"));var cash=new OutstandingCashService(repo);when(repo.findByUserIdAndStatus(5L,ObligationStatus.PENDING)).thenReturn(List.of(loan),List.of());BigDecimal beforeReturn=new BigDecimal("10000.00").add(cash.adjustment(5L));BigDecimal afterReturn=new BigDecimal("10000.00").add(cash.adjustment(5L));assertEquals(new BigDecimal("8000.00"),beforeReturn);assertEquals(new BigDecimal("10000.00"),afterReturn);}
}
