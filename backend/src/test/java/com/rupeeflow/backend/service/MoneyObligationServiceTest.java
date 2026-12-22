package com.rupeeflow.backend.service;

import com.rupeeflow.backend.dto.request.MoneyObligationRequest;
import com.rupeeflow.backend.entity.MoneyObligation;
import com.rupeeflow.backend.entity.User;
import com.rupeeflow.backend.enums.ObligationKind;
import com.rupeeflow.backend.enums.ObligationStatus;
import com.rupeeflow.backend.exception.ResourceNotFoundException;
import com.rupeeflow.backend.repository.MoneyObligationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MoneyObligationServiceTest {
 private AuthService auth; private MoneyObligationRepository records; private MoneyObligationService service;
 private Authentication alice; private User user;
 @BeforeEach void setup(){auth=mock(AuthService.class);records=mock(MoneyObligationRepository.class);service=new MoneyObligationService(auth,records);alice=mock(Authentication.class);when(alice.getName()).thenReturn("alice");user=new User();user.setId(41L);when(auth.currentUser("alice")).thenReturn(user);}
 private MoneyObligation record(long id,ObligationKind kind,LocalDate due,ObligationStatus status){MoneyObligation x=new MoneyObligation();x.setId(id);x.setUser(user);x.setKind(kind);x.setPersonName("Ravi");x.setAmount(new BigDecimal("2000.00"));x.setEventDate(due.minusDays(3));x.setDueDate(due);x.setStatus(status);return x;}
 @Test void remindersStartTwoDaysBeforeIncludeOverdueAndStopWhenSettled(){LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));var soon=record(1,ObligationKind.BORROWED,today.plusDays(2),ObligationStatus.PENDING);var late=record(2,ObligationKind.LENT,today.minusDays(1),ObligationStatus.PENDING);record(3,ObligationKind.LENT,today,ObligationStatus.SETTLED);when(records.findByUserIdAndStatusAndDueDateLessThanEqual(41L,ObligationStatus.PENDING,today.plusDays(2))).thenReturn(List.of(soon,late));var result=service.reminders(alice);assertEquals(2,result.size());assertTrue(result.get(0).reminderActive());assertTrue(result.get(1).overdue());verify(records).findByUserIdAndStatusAndDueDateLessThanEqual(41L,ObligationStatus.PENDING,today.plusDays(2));}
 @Test void listIsScopedToAuthenticatedUser(){when(records.findByUserIdOrderByDueDateAscIdDesc(41L)).thenReturn(List.of());assertTrue(service.list(alice).isEmpty());verify(records).findByUserIdOrderByDueDateAscIdDesc(41L);verify(records,never()).findAll();}
 @Test void authenticatedUserCanCreateTheirOwnRecord(){var request=new MoneyObligationRequest(ObligationKind.BORROWED,"  Ravi  ",new BigDecimal("2000.00"),LocalDate.now(),LocalDate.now().plusDays(5),"school fees");when(records.save(any())).thenAnswer(call->call.getArgument(0));service.create(alice,request);var saved=org.mockito.ArgumentCaptor.forClass(MoneyObligation.class);verify(records).save(saved.capture());assertSame(user,saved.getValue().getUser());assertEquals("Ravi",saved.getValue().getPersonName());assertEquals(ObligationStatus.PENDING,saved.getValue().getStatus());}
 @Test void authenticatedUserCanUpdateTheirOwnPendingRecord(){var existing=record(7,ObligationKind.BORROWED,LocalDate.now().plusDays(3),ObligationStatus.PENDING);when(records.findByIdAndUserId(7L,41L)).thenReturn(Optional.of(existing));when(records.save(existing)).thenReturn(existing);var request=new MoneyObligationRequest(ObligationKind.LENT,"Amit",new BigDecimal("50.00"),LocalDate.now(),LocalDate.now().plusDays(2),null);var result=service.update(alice,7L,request);assertEquals(ObligationKind.LENT,result.kind());assertEquals("Amit",result.personName());verify(records).findByIdAndUserId(7L,41L);verify(records).save(existing);}
 @Test void anotherUsersRecordIsNotFoundForUpdateOrSettlement(){when(records.findByIdAndUserId(9L,41L)).thenReturn(Optional.empty());var request=new MoneyObligationRequest(ObligationKind.BORROWED,"Ravi",new BigDecimal("20.00"),LocalDate.now(),LocalDate.now().plusDays(1),null);assertThrows(ResourceNotFoundException.class,()->service.update(alice,9L,request));assertThrows(ResourceNotFoundException.class,()->service.settle(alice,9L));verify(records,never()).save(any());}
 @Test void dueDateBeforeEventDateIsRejected(){var request=new MoneyObligationRequest(ObligationKind.LENT,"Amit",new BigDecimal("20.00"),LocalDate.now(),LocalDate.now().minusDays(1),null);assertThrows(com.rupeeflow.backend.exception.BadRequestException.class,()->service.create(alice,request));verify(records,never()).save(any());}
 @Test void eventDateInTheFutureIsRejected(){LocalDate future=LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);var request=new MoneyObligationRequest(ObligationKind.BORROWED,"Ravi",new BigDecimal("20.00"),future,future.plusDays(1),null);assertThrows(com.rupeeflow.backend.exception.BadRequestException.class,()->service.create(alice,request));verify(records,never()).save(any());}
 @Test void settlementRetainsRecordAndStopsItsReminder(){LocalDate due=LocalDate.now(ZoneId.of("Asia/Kolkata"));var x=record(4,ObligationKind.LENT,due,ObligationStatus.PENDING);when(records.findByIdAndUserId(4L,41L)).thenReturn(Optional.of(x));when(records.save(x)).thenReturn(x);var result=service.settle(alice,4L);assertEquals(ObligationStatus.SETTLED,result.status());assertFalse(result.reminderActive());assertNotNull(result.settledAt());verify(records).save(x);}
 @Test void reminderIsNotActiveBeforeTwoDayWindow(){LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));var later=record(8,ObligationKind.BORROWED,today.plusDays(3),ObligationStatus.PENDING);when(records.findByUserIdAndStatusAndDueDateLessThanEqual(41L,ObligationStatus.PENDING,today.plusDays(2))).thenReturn(List.of(later));assertTrue(service.reminders(alice).isEmpty());}
}
