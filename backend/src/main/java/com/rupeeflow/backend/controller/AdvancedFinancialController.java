package com.rupeeflow.backend.controller;
import com.rupeeflow.backend.dto.request.AdvancedDtos.*; import com.rupeeflow.backend.dto.response.AdvancedDtos.*; import com.rupeeflow.backend.enums.ChallengeStatus; import com.rupeeflow.backend.service.AdvancedFinancialService; import jakarta.validation.Valid; import org.springframework.format.annotation.DateTimeFormat; import org.springframework.http.*; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
import java.time.LocalDate; import java.util.*;
@RestController
public class AdvancedFinancialController {
 private final AdvancedFinancialService service;
 public AdvancedFinancialController(AdvancedFinancialService service){this.service=service;}
 @GetMapping("/api/budgets") public List<BudgetResponse> budgets(Authentication a){return service.budgets(a);}
 @GetMapping("/api/budgets/{id}") public BudgetResponse budget(Authentication a,@PathVariable Long id){return service.getBudget(a,id);}
 @PostMapping("/api/budgets") public ResponseEntity<BudgetResponse> createBudget(Authentication a,@Valid @RequestBody BudgetRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createBudget(a,r));}
 @PutMapping("/api/budgets/{id}") public BudgetResponse updateBudget(Authentication a,@PathVariable Long id,@Valid @RequestBody BudgetRequest r){return service.updateBudget(a,id,r);}
 @DeleteMapping("/api/budgets/{id}") public ResponseEntity<Void> deleteBudget(Authentication a,@PathVariable Long id){service.deleteBudget(a,id);return ResponseEntity.noContent().build();}
 @GetMapping("/api/savings-goals") public List<GoalResponse> goals(Authentication a){return service.goals(a);}
 @GetMapping("/api/savings-goals/{id}") public GoalResponse goal(Authentication a,@PathVariable Long id){return service.goal(a,id);}
 @PostMapping("/api/savings-goals") public ResponseEntity<GoalResponse> createGoal(Authentication a,@Valid @RequestBody GoalRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createGoal(a,r));}
 @PutMapping("/api/savings-goals/{id}") public GoalResponse updateGoal(Authentication a,@PathVariable Long id,@Valid @RequestBody GoalRequest r){return service.updateGoal(a,id,r);}
 @DeleteMapping("/api/savings-goals/{id}") public ResponseEntity<Void> deleteGoal(Authentication a,@PathVariable Long id){service.deleteGoal(a,id);return ResponseEntity.noContent().build();}
 @GetMapping("/api/savings-goals/{id}/contributions") public List<ContributionResponse> contributions(Authentication a,@PathVariable Long id){return service.contributions(a,id);}
 @PostMapping("/api/savings-goals/{id}/contributions") public ResponseEntity<ContributionResponse> addContribution(Authentication a,@PathVariable Long id,@Valid @RequestBody ContributionRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.addContribution(a,id,r));}
 @DeleteMapping("/api/savings-goals/{id}/contributions/{entryId}") public ResponseEntity<Void> deleteContribution(Authentication a,@PathVariable Long id,@PathVariable Long entryId){service.deleteContribution(a,id,entryId);return ResponseEntity.noContent().build();}
 @GetMapping("/api/challenges") public List<ChallengeResponse> challenges(Authentication a){return service.challenges(a);}
 @GetMapping("/api/challenges/templates") public List<Map<String,Object>> challengeTemplates(){
  return List.of(
   Map.of("type","INCREASING","name","30-day increasing","description","Start at ₹1 and increase by ₹1 daily","durationDays",30,"baseAmount",1,"stepAmount",1,"targetAmount",465),
   Map.of("type","REVERSE","name","30-day reverse","description","Start at ₹30 and decrease by ₹1 daily","durationDays",30,"baseAmount",30,"stepAmount",1,"targetAmount",465),
   Map.of("type","FIXED","name","30-day fixed","description","Save ₹50 each day","durationDays",30,"baseAmount",50,"stepAmount",0,"targetAmount",1500),
   Map.of("type","CUSTOM","name","₹1,000 selected days","description","Edit this sample selected-day schedule before creating","durationDays",30,"baseAmount",0,"stepAmount",0,"targetAmount",1000,
    "customSchedule",List.of(Map.of("dayNumber",1,"plannedAmount",300),Map.of("dayNumber",5,"plannedAmount",200),Map.of("dayNumber",10,"plannedAmount",200),Map.of("dayNumber",20,"plannedAmount",200),Map.of("dayNumber",30,"plannedAmount",100))),
   Map.of("type","CUSTOM","name","Build a custom schedule","description","Choose the saving days and amounts yourself","durationDays",30,"baseAmount",0,"stepAmount",0,"targetAmount",0,"customSchedule",List.of())
  );
 }
 @PostMapping("/api/challenges") public ResponseEntity<ChallengeResponse> createChallenge(Authentication a,@Valid @RequestBody ChallengeRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createChallenge(a,r));}
 @GetMapping("/api/challenges/{id}") public ChallengeResponse challenge(Authentication a,@PathVariable Long id){return service.challenge(a,id);}
 @GetMapping("/api/challenges/{id}/entries") public List<ChallengeEntryResponse> entries(Authentication a,@PathVariable Long id){return service.entries(a,id);}
 @PostMapping("/api/challenges/{id}/entries") public ChallengeEntryResponse entry(Authentication a,@PathVariable Long id,@Valid @RequestBody ChallengeEntryRequest r){return service.addEntry(a,id,r);}
 @DeleteMapping("/api/challenges/{id}/entries/{entryId}") public ResponseEntity<Void> deleteEntry(Authentication a,@PathVariable Long id,@PathVariable Long entryId){service.deleteEntry(a,id,entryId);return ResponseEntity.noContent().build();}
 @PatchMapping("/api/challenges/{id}/status") public ChallengeResponse status(Authentication a,@PathVariable Long id,@Valid @RequestBody StatusRequest r){return service.status(a,id,r);}
 @GetMapping("/api/allowance") public AllowanceResponse allowance(Authentication a,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to){return service.allowance(a,from,to);}
 @GetMapping("/api/allowance/breakdown") public Map<String,Object> allowanceBreakdown(Authentication a,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to){return service.allowance(a,from,to).breakdown();}
 @GetMapping("/api/bills") public List<BillResponse> bills(Authentication a){return service.billList(a);}
 @GetMapping("/api/bills/upcoming") public List<BillResponse> upcoming(Authentication a){return service.upcoming(a);}
 @GetMapping("/api/bills/overdue") public List<BillResponse> overdue(Authentication a){return service.overdue(a);}
 @GetMapping("/api/bills/{id}/payments") public List<BillPaymentResponse> billPaymentHistory(Authentication a,@PathVariable Long id){return service.billPaymentHistory(a,id);}
 @PostMapping("/api/bills") public ResponseEntity<BillResponse> createBill(Authentication a,@Valid @RequestBody BillRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createBill(a,r));}
 @PutMapping("/api/bills/{id}") public BillResponse updateBill(Authentication a,@PathVariable Long id,@Valid @RequestBody BillRequest r){return service.updateBill(a,id,r);}
 @DeleteMapping("/api/bills/{id}") public ResponseEntity<Void> deleteBill(Authentication a,@PathVariable Long id){service.deleteBill(a,id);return ResponseEntity.noContent().build();}
 @PostMapping("/api/bills/{id}/payments") public BillResponse payBill(Authentication a,@PathVariable Long id,@Valid @RequestBody BillPaymentRequest r){return service.payBill(a,id,r);}
 @GetMapping("/api/splits") public List<SplitResponse> splits(Authentication a){return service.splitList(a);}
 @GetMapping("/api/splits/{id}") public SplitResponse split(Authentication a,@PathVariable Long id){return service.getSplit(a,id);}
 @PostMapping("/api/splits") public ResponseEntity<SplitResponse> createSplit(Authentication a,@Valid @RequestBody SplitRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createSplit(a,r));}
 @PutMapping("/api/splits/{id}") public SplitResponse updateSplit(Authentication a,@PathVariable Long id,@Valid @RequestBody SplitRequest r){return service.updateSplit(a,id,r);}
 @DeleteMapping("/api/splits/{id}") public ResponseEntity<Void> deleteSplit(Authentication a,@PathVariable Long id){service.deleteSplit(a,id);return ResponseEntity.noContent().build();}
 @PostMapping("/api/splits/{id}/participants/{participantId}/settlements") public ResponseEntity<SettlementResponse> settle(Authentication a,@PathVariable Long id,@PathVariable Long participantId,@Valid @RequestBody SettlementRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.settle(a,id,participantId,r));}
 @GetMapping("/api/notifications") public List<NotificationResponse> notifications(Authentication a){return service.notifications(a);}
 @PatchMapping("/api/notifications/{id}/read") public ResponseEntity<Void> read(Authentication a,@PathVariable Long id){service.readNotification(a,id);return ResponseEntity.noContent().build();}
 @PatchMapping("/api/notifications/read-all") public ResponseEntity<Void> readAll(Authentication a){service.readAll(a);return ResponseEntity.noContent().build();}
}
