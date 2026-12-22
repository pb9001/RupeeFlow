package com.rupeeflow.backend.service;
import com.rupeeflow.backend.dto.request.MoneyObligationRequest;
import com.rupeeflow.backend.dto.response.MoneyObligationResponse;
import com.rupeeflow.backend.entity.MoneyObligation;
import com.rupeeflow.backend.enums.*;
import com.rupeeflow.backend.exception.ResourceNotFoundException;
import com.rupeeflow.backend.exception.BadRequestException;
import com.rupeeflow.backend.repository.MoneyObligationRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.List;

@Service
public class MoneyObligationService {
 private final AuthService auth; private final MoneyObligationRepository records;
 public MoneyObligationService(AuthService auth,MoneyObligationRepository records){this.auth=auth;this.records=records;}
 @Transactional(readOnly=true) public List<MoneyObligationResponse> list(Authentication a){return records.findByUserIdOrderByDueDateAscIdDesc(uid(a)).stream().map(this::response).toList();}
 @Transactional(readOnly=true) public List<MoneyObligationResponse> reminders(Authentication a){LocalDate today=today();return records.findByUserIdAndStatusAndDueDateLessThanEqual(uid(a),ObligationStatus.PENDING,today.plusDays(2)).stream().map(this::response).filter(MoneyObligationResponse::reminderActive).toList();}
 @Transactional public MoneyObligationResponse create(Authentication a,MoneyObligationRequest r){validateDates(r);MoneyObligation x=new MoneyObligation();x.setUser(auth.currentUser(a.getName()));apply(x,r);x.setStatus(ObligationStatus.PENDING);return response(records.save(x));}
 @Transactional public MoneyObligationResponse update(Authentication a,long id,MoneyObligationRequest r){validateDates(r);MoneyObligation x=owned(a,id);if(x.getStatus()!=ObligationStatus.PENDING)throw new IllegalStateException("Settled records cannot be changed.");apply(x,r);return response(records.save(x));}
 @Transactional public MoneyObligationResponse settle(Authentication a,long id){MoneyObligation x=owned(a,id);if(x.getStatus()==ObligationStatus.PENDING){x.setStatus(ObligationStatus.SETTLED);x.setSettledAt(LocalDateTime.now(ZoneId.of("Asia/Kolkata")));}return response(records.save(x));}
 private long uid(Authentication a){return auth.currentUser(a.getName()).getId();}
 private MoneyObligation owned(Authentication a,long id){return records.findByIdAndUserId(id,uid(a)).orElseThrow(()->new ResourceNotFoundException("Money record not found"));}
 private void apply(MoneyObligation x,MoneyObligationRequest r){x.setKind(r.kind());x.setPersonName(r.personName().trim());x.setAmount(r.amount());x.setEventDate(r.eventDate());x.setDueDate(r.dueDate());x.setNote(r.note()==null||r.note().isBlank()?null:r.note().trim());}
 private void validateDates(MoneyObligationRequest r){if(r.eventDate().isAfter(today()))throw new BadRequestException("Borrowed or lent date cannot be in the future.");if(r.dueDate().isBefore(r.eventDate()))throw new BadRequestException("Due date cannot be before the borrowed or lent date.");}
 private LocalDate today(){return LocalDate.now(ZoneId.of("Asia/Kolkata"));}
 private MoneyObligationResponse response(MoneyObligation x){LocalDate today=today();boolean active=x.getStatus()==ObligationStatus.PENDING&&!x.getDueDate().isAfter(today.plusDays(2));return new MoneyObligationResponse(x.getId(),x.getKind(),x.getPersonName(),x.getAmount(),x.getEventDate(),x.getDueDate(),x.getNote(),x.getStatus(),active,active&&x.getDueDate().isBefore(today),x.getSettledAt());}
}
