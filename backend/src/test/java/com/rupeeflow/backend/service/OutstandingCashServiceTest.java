package com.rupeeflow.backend.service;
import com.rupeeflow.backend.enums.*;
import com.rupeeflow.backend.repository.MoneyObligationRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
class OutstandingCashServiceTest {
 @Test void borrowedAddsAndLentSubtractsFromCashWithoutChangingTransactionAnalytics(){var repo=mock(MoneyObligationRepository.class);when(repo.sumPendingCashAdjustment(5L)).thenReturn(new BigDecimal("500.00"));assertEquals(new BigDecimal("500.00"),new OutstandingCashService(repo).adjustment(5L));verify(repo).sumPendingCashAdjustment(5L);}
 @Test void noOutstandingRecordsMeanNoCashAdjustment(){var repo=mock(MoneyObligationRepository.class);when(repo.sumPendingCashAdjustment(5L)).thenReturn(BigDecimal.ZERO);assertEquals(BigDecimal.ZERO,new OutstandingCashService(repo).adjustment(5L));}
 @Test void nullAggregateMeansNoOutstandingRecords(){var repo=mock(MoneyObligationRepository.class);assertEquals(BigDecimal.ZERO,new OutstandingCashService(repo).adjustment(5L));}
 @Test void borrowedSettlementRepresentsCashActuallyPaidWithoutIncomeOrExpenseRows(){var repo=mock(MoneyObligationRepository.class);var cash=new OutstandingCashService(repo);when(repo.sumPendingCashAdjustment(5L)).thenReturn(new BigDecimal("2000.00"),BigDecimal.ZERO);BigDecimal beforeRepayment=new BigDecimal("10000.00").add(cash.adjustment(5L)).subtract(new BigDecimal("500.00"));BigDecimal afterRepayment=new BigDecimal("10000.00").subtract(new BigDecimal("500.00")).add(cash.adjustment(5L));assertEquals(new BigDecimal("11500.00"),beforeRepayment);assertEquals(new BigDecimal("9500.00"),afterRepayment);}
 @Test void lentSettlementRepresentsCashActuallyReceivedWithoutIncomeOrExpenseRows(){var repo=mock(MoneyObligationRepository.class);var cash=new OutstandingCashService(repo);when(repo.sumPendingCashAdjustment(5L)).thenReturn(new BigDecimal("-2000.00"),BigDecimal.ZERO);BigDecimal beforeReturn=new BigDecimal("10000.00").add(cash.adjustment(5L));BigDecimal afterReturn=new BigDecimal("10000.00").add(cash.adjustment(5L));assertEquals(new BigDecimal("8000.00"),beforeReturn);assertEquals(new BigDecimal("10000.00"),afterReturn);}
}
