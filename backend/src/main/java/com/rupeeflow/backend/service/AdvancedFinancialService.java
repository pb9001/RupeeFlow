package com.rupeeflow.backend.service;
import com.rupeeflow.backend.dto.request.AdvancedDtos.*; import com.rupeeflow.backend.dto.response.AdvancedDtos.*; import com.rupeeflow.backend.entity.*; import com.rupeeflow.backend.enums.*; import com.rupeeflow.backend.exception.*; import com.rupeeflow.backend.repository.*;
import org.springframework.security.core.Authentication; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.math.*; import java.time.*; import java.util.*;
@Service
public class AdvancedFinancialService {
 private static final BigDecimal MAX_MONEY=new BigDecimal("9999999999999.99");
 private final AuthService auth;private final BudgetRepository budgets;private final TransactionRepository transactions;private final SavingsGoalRepository goals;private final SavingsContributionRepository contributions;private final SavingChallengeRepository challenges;private final ChallengeEntryRepository entries;private final RecurringBillRepository bills;private final BillPaymentRepository billPayments;private final CategoryRepository categories;private final SplitExpenseRepository splits;private final SplitParticipantRepository participants;private final SplitSettlementRepository settlements;private final NotificationRepository notifications;private final OutstandingCashService outstandingCash;
 public AdvancedFinancialService(AuthService auth,BudgetRepository budgets,TransactionRepository transactions,SavingsGoalRepository goals,SavingsContributionRepository contributions,SavingChallengeRepository challenges,ChallengeEntryRepository entries,RecurringBillRepository bills,BillPaymentRepository billPayments,CategoryRepository categories,SplitExpenseRepository splits,SplitParticipantRepository participants,SplitSettlementRepository settlements,NotificationRepository notifications,OutstandingCashService outstandingCash){this.auth=auth;this.budgets=budgets;this.transactions=transactions;this.goals=goals;this.contributions=contributions;this.challenges=challenges;this.entries=entries;this.bills=bills;this.billPayments=billPayments;this.categories=categories;this.splits=splits;this.participants=participants;this.settlements=settlements;this.notifications=notifications;this.outstandingCash=outstandingCash;}
 private Category expenseCategory(Long id, Long owner) {
  return categories.findByIdAndActiveTrue(id)
    .filter(c -> c.getType()==TransactionType.EXPENSE && (c.getUser()==null || c.getUser().getId().equals(owner)))
    .orElseThrow(() -> new ResourceNotFoundException("Expense category unavailable"));
 }
 public List<BudgetResponse> budgets(Authentication a){Long uid=auth.currentUser(a.getName()).getId();List<Budget> rows=budgets.findByUserIdOrderByStartDateDesc(uid);if(rows.isEmpty())return List.of();LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));Map<Long,BigDecimal> spentByBudget=new HashMap<>();for(Object[] row:budgets.sumSpentByBudget(uid,today))spentByBudget.put((Long)row[0],(BigDecimal)row[1]);return rows.stream().map(b->budgetResponse(b,spentByBudget.getOrDefault(b.getId(),BigDecimal.ZERO))).toList();}
 @Transactional public BudgetResponse createBudget(Authentication a,BudgetRequest r){User u=auth.currentUser(a.getName());if(r.endDate().isBefore(r.startDate()))throw new BadRequestException("End date cannot be before start date");Category c=null;if(r.categoryId()!=null)c=expenseCategory(r.categoryId(),u.getId());for(Budget b:budgets.findOverlapping(u.getId(),r.startDate(),r.endDate())){Long existing=b.getCategory()==null?null:b.getCategory().getId();if(Objects.equals(existing,r.categoryId()))throw new DuplicateResourceException("Overlapping budget exists for this scope");}Budget b=new Budget();b.setUser(u);b.setName(r.name());b.setLimitAmount(r.limitAmount().setScale(2,RoundingMode.HALF_UP));b.setStartDate(r.startDate());b.setEndDate(r.endDate());b.setWarningPercentage(r.warningPercentage());b.setCategory(c);budgets.save(b);return budgetResponse(b,u.getId());}
 public BudgetResponse getBudget(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();return budgetResponse(budgets.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Budget not found")),uid);}
 @Transactional public BudgetResponse updateBudget(Authentication a,Long id,BudgetRequest r){Long uid=auth.currentUser(a.getName()).getId();Budget b=budgets.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Budget not found"));if(r.endDate().isBefore(r.startDate()))throw new BadRequestException("End date cannot be before start date");for(Budget other:budgets.findOverlapping(uid,r.startDate(),r.endDate())){if(!other.getId().equals(id) && Objects.equals(other.getCategory()==null?null:other.getCategory().getId(),r.categoryId()))throw new DuplicateResourceException("Overlapping budget exists for this scope");}b.setName(r.name());b.setLimitAmount(r.limitAmount());b.setStartDate(r.startDate());b.setEndDate(r.endDate());b.setWarningPercentage(r.warningPercentage());b.setCategory(r.categoryId()==null?null:expenseCategory(r.categoryId(),uid));budgets.save(b);return budgetResponse(b,uid);}
 @Transactional public void deleteBudget(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();Budget b=budgets.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Budget not found"));budgets.delete(b);}
 private BudgetResponse budgetResponse(Budget b,Long uid){
  Long cid=b.getCategory()==null?null:b.getCategory().getId();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  BigDecimal spent=BigDecimal.ZERO.setScale(2);
  if(!b.getStartDate().isAfter(today)){
   LocalDate through=b.getEndDate().isBefore(today)?b.getEndDate():today;
   spent=money(transactions.sumByScope(uid,TransactionType.EXPENSE,cid,b.getStartDate(),through));
  }
  BigDecimal remaining=money(b.getLimitAmount().subtract(spent));
  int percent=b.getLimitAmount().signum()==0?0:spent.multiply(BigDecimal.valueOf(100)).divide(b.getLimitAmount(),0,RoundingMode.HALF_UP).intValue();
  return new BudgetResponse(b.getId(),b.getName(),b.getLimitAmount(),b.getStartDate(),b.getEndDate(),cid,b.getWarningPercentage(),spent,remaining,percent);
 }
 private BudgetResponse budgetResponse(Budget b,BigDecimal total){BigDecimal spent=b.getStartDate().isAfter(LocalDate.now(ZoneId.of("Asia/Kolkata")))?BigDecimal.ZERO.setScale(2):money(total);BigDecimal remaining=money(b.getLimitAmount().subtract(spent));int percent=b.getLimitAmount().signum()==0?0:spent.multiply(BigDecimal.valueOf(100)).divide(b.getLimitAmount(),0,RoundingMode.HALF_UP).intValue();return new BudgetResponse(b.getId(),b.getName(),b.getLimitAmount(),b.getStartDate(),b.getEndDate(),b.getCategory()==null?null:b.getCategory().getId(),b.getWarningPercentage(),spent,remaining,percent);}

 public List<GoalResponse> goals(Authentication a){Long uid=auth.currentUser(a.getName()).getId();List<SavingsGoal> rows=goals.findByUserIdOrderByCreatedAtDesc(uid);if(rows.isEmpty())return List.of();List<Long> ids=rows.stream().map(SavingsGoal::getId).toList();Map<Long,BigDecimal> totals=new HashMap<>();for(Object[] row:contributions.sumByGoalIds(ids))totals.put((Long)row[0],(BigDecimal)row[1]);return rows.stream().map(g->goalResponse(g,totals.getOrDefault(g.getId(),BigDecimal.ZERO))).toList();}
 public GoalResponse goal(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();return goalResponse(goals.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Savings goal not found")));}
 @Transactional public GoalResponse createGoal(Authentication a,GoalRequest r){User u=auth.currentUser(a.getName());SavingsGoal g=new SavingsGoal();g.setUser(u);g.setName(r.name());g.setDescription(r.description());g.setTargetAmount(r.targetAmount().setScale(2,RoundingMode.HALF_UP));g.setTargetDate(r.targetDate());g.setStatus(r.status()==null?GoalStatus.ACTIVE:r.status());goals.save(g);synchronizeGoalStatus(g);return goalResponse(g);}
 @Transactional(isolation=Isolation.READ_COMMITTED) public GoalResponse updateGoal(Authentication a,Long id,GoalRequest r){Long uid=auth.currentUser(a.getName()).getId();SavingsGoal g=goals.findLockedByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Savings goal not found"));GoalStatus previous=g.getStatus();g.setName(r.name());g.setDescription(r.description());g.setTargetAmount(r.targetAmount().setScale(2,RoundingMode.HALF_UP));g.setTargetDate(r.targetDate());if(r.status()!=null)g.setStatus(r.status());synchronizeGoalStatus(g);notifyGoalCompletion(g,previous);return goalResponse(g);}
 @Transactional(isolation=Isolation.READ_COMMITTED) public void deleteGoal(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();SavingsGoal g=goals.findLockedByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Savings goal not found"));contributions.deleteAll(contributions.findByGoalIdOrderByContributionDateDesc(id));goals.delete(g);}
 public List<ContributionResponse> contributions(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();goals.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Savings goal not found"));return contributions.findByGoalIdOrderByContributionDateDesc(id).stream().map(c->new ContributionResponse(c.getId(),c.getAmount(),c.getContributionDate(),c.getNote())).toList();}
 @Transactional(isolation=Isolation.READ_COMMITTED) public ContributionResponse addContribution(Authentication a,Long id,ContributionRequest r){Long uid=auth.currentUser(a.getName()).getId();SavingsGoal g=goals.findLockedByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Savings goal not found"));GoalStatus previous=g.getStatus();SavingsContribution c=new SavingsContribution();c.setGoal(g);c.setAmount(r.amount().setScale(2,RoundingMode.HALF_UP));c.setContributionDate(r.contributionDate());c.setNote(r.note());contributions.save(c);synchronizeGoalStatus(g);notifyGoalCompletion(g,previous);return new ContributionResponse(c.getId(),c.getAmount(),c.getContributionDate(),c.getNote());}
 @Transactional(isolation=Isolation.READ_COMMITTED) public void deleteContribution(Authentication a,Long id,Long entryId){Long uid=auth.currentUser(a.getName()).getId();SavingsGoal g=goals.findLockedByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Savings goal not found"));SavingsContribution c=contributions.findByIdAndGoalId(entryId,id).orElseThrow(()->new ResourceNotFoundException("Contribution not found"));contributions.delete(c);synchronizeGoalStatus(g);}
 private void synchronizeGoalStatus(SavingsGoal g){if(g.getStatus()==GoalStatus.CANCELLED)return;g.setStatus(contributions.sumByGoal(g.getId()).compareTo(g.getTargetAmount())>=0?GoalStatus.COMPLETED:GoalStatus.ACTIVE);goals.save(g);}
 private void notifyGoalCompletion(SavingsGoal g,GoalStatus previous){
  if(previous==GoalStatus.COMPLETED||g.getStatus()!=GoalStatus.COMPLETED)return;
  BigDecimal saved=money(contributions.sumByGoal(g.getId()));
  String key="SAVINGS_GOAL_COMPLETED_"+g.getId()+"_"+money(g.getTargetAmount()).toPlainString()+"_"+saved.toPlainString();
  if(notifications.findByUserIdAndDeduplicationKey(g.getUser().getId(),key).isPresent())return;
  Notification n=new Notification();n.setUser(g.getUser());n.setType(NotificationType.SAVINGS);
  n.setTitle("Savings goal completed: "+g.getName());n.setMessage("Recorded contributions reached the "+money(g.getTargetAmount()).toPlainString()+" goal target.");
  n.setDeduplicationKey(key);notifications.save(n);
 }
 private GoalResponse goalResponse(SavingsGoal g){
  return goalResponse(g,contributions.sumByGoal(g.getId()));
 }
 private GoalResponse goalResponse(SavingsGoal g,BigDecimal amount){
  BigDecimal sum=money(amount==null?BigDecimal.ZERO:amount),remaining=money(g.getTargetAmount().subtract(sum).max(BigDecimal.ZERO));
  BigDecimal progress=sum.multiply(BigDecimal.valueOf(100)).divide(g.getTargetAmount(),1,RoundingMode.HALF_UP).min(BigDecimal.valueOf(100));
  Integer daysRemaining=null,overdueDays=null;BigDecimal suggested=null;
  if(g.getTargetDate()!=null){
   LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
   daysRemaining=g.getTargetDate().isBefore(today)?0:Math.toIntExact(java.time.temporal.ChronoUnit.DAYS.between(today,g.getTargetDate()));
   overdueDays=g.getStatus()==GoalStatus.ACTIVE&&remaining.signum()>0&&g.getTargetDate().isBefore(today)
     ?Math.toIntExact(java.time.temporal.ChronoUnit.DAYS.between(g.getTargetDate(),today)):0;
   if(g.getStatus()==GoalStatus.ACTIVE&&remaining.signum()>0&&!g.getTargetDate().isBefore(today)){
    long days=java.time.temporal.ChronoUnit.DAYS.between(today,g.getTargetDate())+1;
    suggested=remaining.divide(BigDecimal.valueOf(days),2,RoundingMode.CEILING);
   }
  }
  return new GoalResponse(g.getId(),g.getName(),g.getDescription(),money(g.getTargetAmount()),g.getTargetDate(),g.getStatus(),sum,remaining,progress,daysRemaining,overdueDays,suggested);
 }
 public List<ChallengeResponse> challenges(Authentication a){Long uid=auth.currentUser(a.getName()).getId();List<ChallengeResponse> out=new ArrayList<>();for(SavingChallenge c:challenges.findByUserIdOrderByCreatedAtDesc(uid))out.add(challengeResponse(c));return out;}
 @Transactional public ChallengeResponse createChallenge(Authentication a,ChallengeRequest r){
  if(r.durationDays()<1||r.durationDays()>365)throw new BadRequestException("Challenge duration must be from 1 to 365 days");
  BigDecimal base=money(r.baseAmount()==null?BigDecimal.ZERO:r.baseAmount());
  BigDecimal step=money(r.stepAmount()==null?BigDecimal.ZERO:r.stepAmount());
  Map<Integer,BigDecimal> customAmounts=new HashMap<>();
  BigDecimal customTotal=BigDecimal.ZERO;
  if(r.challengeType()==ChallengeType.CUSTOM){
   if(r.customSchedule()==null||r.customSchedule().isEmpty())throw new BadRequestException("Add at least one day to the custom saving schedule");
   for(ChallengeScheduleDayRequest day:r.customSchedule()){
    if(day==null)throw new BadRequestException("Custom saving schedule contains an empty day");
    if(day.dayNumber()>r.durationDays())throw new BadRequestException("Custom saving day exceeds challenge duration");
    BigDecimal amount=money(day.plannedAmount());
    if(customAmounts.putIfAbsent(day.dayNumber(),amount)!=null)throw new BadRequestException("Custom schedule contains a duplicate day number");
    customTotal=customTotal.add(amount);
   }
   if(customTotal.signum()==0)throw new BadRequestException("Custom schedule must include a positive planned saving amount");
   if(customTotal.compareTo(money(r.targetAmount()))!=0)throw new BadRequestException("Custom schedule total must equal the challenge target");
  }else if(r.customSchedule()!=null&&!r.customSchedule().isEmpty()){
   throw new BadRequestException("A custom daily schedule is only valid for a CUSTOM challenge");
  }
  if(r.challengeType()==ChallengeType.REVERSE
    &&base.subtract(step.multiply(BigDecimal.valueOf(r.durationDays()-1L))).signum()<0)
   throw new BadRequestException("Reverse challenge daily amounts cannot be negative");
  try{r.startDate().plusDays(r.durationDays()-1L);}catch(DateTimeException exception){throw new BadRequestException("Challenge schedule dates are out of range");}
  User u=auth.currentUser(a.getName());
  SavingChallenge c=new SavingChallenge();c.setUser(u);c.setName(r.name());c.setChallengeType(r.challengeType());c.setStartDate(r.startDate());c.setDurationDays(r.durationDays());c.setBaseAmount(base);c.setStepAmount(step);c.setTargetAmount(money(r.targetAmount()));c.setStatus(ChallengeStatus.ACTIVE);challenges.save(c);
  for(int day=1;day<=r.durationDays();day++){
   BigDecimal amount=r.challengeType()==ChallengeType.CUSTOM
     ?customAmounts.getOrDefault(day,BigDecimal.ZERO.setScale(2))
     :planned(c,day);
   if(amount.signum()<0||amount.compareTo(MAX_MONEY)>0)throw new BadRequestException("Planned daily amount is outside the supported monetary range");
   ChallengeEntry e=new ChallengeEntry();e.setChallenge(c);e.setDayNumber(day);e.setSavingDate(r.startDate().plusDays(day-1L));e.setPlannedAmount(amount);e.setSavedAmount(BigDecimal.ZERO.setScale(2));entries.save(e);
  }
  return challengeResponse(c);
 }
 public ChallengeResponse challenge(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();return challengeResponse(challenges.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Challenge not found")));}
 public List<ChallengeEntryResponse> entries(Authentication a,Long id){
  Long uid=auth.currentUser(a.getName()).getId();SavingChallenge c=challenges.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Challenge not found"));
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  return entries.findByChallengeIdOrderByDayNumberAsc(id).stream().map(e->entryResponse(c,e,today)).toList();
 }
 @Transactional public ChallengeEntryResponse addEntry(Authentication a,Long id,ChallengeEntryRequest r){
  Long uid=auth.currentUser(a.getName()).getId();SavingChallenge c=challenges.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Challenge not found"));
  if(c.getStatus()!=ChallengeStatus.ACTIVE)throw new BadRequestException("Resume an active challenge before recording savings");
  if(r.dayNumber()>c.getDurationDays())throw new BadRequestException("Day exceeds challenge duration");
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  if(r.savingDate().isBefore(c.getStartDate())||r.savingDate().isAfter(today))throw new BadRequestException("Actual saving date must be between the challenge start date and today");
  ChallengeEntry e=entries.findByChallengeIdAndDayNumber(id,r.dayNumber()).orElseThrow(()->new ResourceNotFoundException("Challenge day not found"));
  if(e.getPlannedAmount().signum()==0&&r.savedAmount().signum()>0)throw new BadRequestException("Rest days do not accept challenge savings");
  e.setSavingDate(r.savedAmount().signum()>0?r.savingDate():scheduledDate(c,e.getDayNumber()));e.setSavedAmount(money(r.savedAmount()));e.setCompletedAt(r.savedAmount().signum()>0?LocalDateTime.now():null);entries.save(e);
  synchronizeChallengeStatus(c);
  return entryResponse(c,e,today);
 }
 @Transactional public void deleteEntry(Authentication a,Long id,Long entryId){
  Long uid=auth.currentUser(a.getName()).getId();SavingChallenge c=challenges.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Challenge not found"));
  ChallengeEntry e=entries.findByIdAndChallengeId(entryId,id).orElseThrow(()->new ResourceNotFoundException("Challenge entry not found"));
  e.setSavedAmount(BigDecimal.ZERO.setScale(2));e.setSavingDate(scheduledDate(c,e.getDayNumber()));e.setCompletedAt(null);entries.save(e);synchronizeChallengeStatus(c);
 }
 @Transactional public ChallengeResponse status(Authentication a,Long id,StatusRequest r){
  Long uid=auth.currentUser(a.getName()).getId();SavingChallenge c=challenges.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Challenge not found"));
  ChallengeStatus current=c.getStatus(),requested=r.status();
  if(current==ChallengeStatus.CANCELLED&&requested!=ChallengeStatus.CANCELLED)throw new BadRequestException("Cancelled challenges cannot be resumed or completed");
  if(current==ChallengeStatus.COMPLETED&&requested!=ChallengeStatus.COMPLETED)throw new BadRequestException("Completed challenges cannot be paused, resumed, or cancelled");
  if(requested==ChallengeStatus.CANCELLED){
   if(current==ChallengeStatus.COMPLETED||current==ChallengeStatus.CANCELLED)throw new BadRequestException("Completed or cancelled challenges cannot be cancelled again");
   c.setStatus(ChallengeStatus.CANCELLED);
  }else if(requested==ChallengeStatus.PAUSED){
   if(current!=ChallengeStatus.ACTIVE)throw new BadRequestException("Only an active challenge can be paused");
   c.setStatus(ChallengeStatus.PAUSED);
  }else if(requested==ChallengeStatus.ACTIVE){
   if(current!=ChallengeStatus.PAUSED)throw new BadRequestException("Only a paused challenge can be resumed");
   BigDecimal saved=challengeSaved(entries.findByChallengeIdOrderByDayNumberAsc(id));
   c.setStatus(saved.compareTo(c.getTargetAmount())>=0?ChallengeStatus.COMPLETED:ChallengeStatus.ACTIVE);
  }else{
   BigDecimal saved=challengeSaved(entries.findByChallengeIdOrderByDayNumberAsc(id));
   if(saved.compareTo(c.getTargetAmount())<0)throw new BadRequestException("A challenge is complete only after recorded savings reach its target");
   c.setStatus(ChallengeStatus.COMPLETED);
  }
  challenges.save(c);return challengeResponse(c);
 }
 private BigDecimal planned(SavingChallenge c,int day){return switch(c.getChallengeType()){case INCREASING->c.getBaseAmount().add(c.getStepAmount().multiply(BigDecimal.valueOf(day-1L)));case REVERSE->c.getBaseAmount().subtract(c.getStepAmount().multiply(BigDecimal.valueOf(day-1L)));case FIXED->c.getBaseAmount();case CUSTOM->throw new IllegalStateException("Custom challenge schedule must be supplied explicitly");};}
 private void synchronizeChallengeStatus(SavingChallenge c){
  if(c.getStatus()==ChallengeStatus.CANCELLED||c.getStatus()==ChallengeStatus.PAUSED)return;
  BigDecimal saved=challengeSaved(entries.findByChallengeIdOrderByDayNumberAsc(c.getId()));
  c.setStatus(saved.compareTo(c.getTargetAmount())>=0?ChallengeStatus.COMPLETED:ChallengeStatus.ACTIVE);challenges.save(c);
 }
 private BigDecimal challengeSaved(List<ChallengeEntry> rows){return rows.stream().map(ChallengeEntry::getSavedAmount).reduce(BigDecimal.ZERO,BigDecimal::add);}
 private ChallengeResponse challengeResponse(SavingChallenge c){
  List<ChallengeEntry> rows=entries.findByChallengeIdOrderByDayNumberAsc(c.getId());LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  BigDecimal saved=challengeSaved(rows),totalPlanned=BigDecimal.ZERO,outstanding=BigDecimal.ZERO,todayPlanned=BigDecimal.ZERO,missedOutstanding=BigDecimal.ZERO;
  int completedDays=0,missedDays=0,futureSavingDays=0;
  for(ChallengeEntry e:rows){
   BigDecimal planned=e.getPlannedAmount(),unmet=planned.subtract(e.getSavedAmount()).max(BigDecimal.ZERO);LocalDate scheduled=scheduledDate(c,e.getDayNumber());
   totalPlanned=totalPlanned.add(planned);outstanding=outstanding.add(unmet);
   if(scheduled.equals(today))todayPlanned=todayPlanned.add(planned);
   ChallengeEntryState state=entryState(c,e,scheduled,today);
   if(planned.signum()>0&&e.getSavedAmount().compareTo(planned)>=0)completedDays++;
   if(state==ChallengeEntryState.MISSED)missedDays++;
   if(c.getStatus()==ChallengeStatus.ACTIVE&&scheduled.isBefore(today)&&unmet.signum()>0)missedOutstanding=missedOutstanding.add(unmet);
   if(c.getStatus()==ChallengeStatus.ACTIVE&&scheduled.isAfter(today)&&planned.signum()>0&&unmet.signum()>0)futureSavingDays++;
  }
  BigDecimal remaining=c.getTargetAmount().subtract(saved).max(BigDecimal.ZERO);
  BigDecimal progress=saved.multiply(BigDecimal.valueOf(100)).divide(c.getTargetAmount(),1,RoundingMode.HALF_UP)
    .min(BigDecimal.valueOf(100));
  BigDecimal catchUp=missedOutstanding.signum()>0&&futureSavingDays>0
    ?missedOutstanding.divide(BigDecimal.valueOf(futureSavingDays),2,RoundingMode.CEILING):null;
  LocalDate lastDay=scheduledDate(c,c.getDurationDays());
  int remainingDays=c.getStatus()==ChallengeStatus.COMPLETED||c.getStatus()==ChallengeStatus.CANCELLED||lastDay.isBefore(today)
    ?0:Math.toIntExact(java.time.temporal.ChronoUnit.DAYS.between(today,lastDay)+1);
  return new ChallengeResponse(c.getId(),c.getName(),c.getChallengeType(),c.getStartDate(),c.getDurationDays(),c.getTargetAmount(),c.getStatus(),
    money(totalPlanned),money(saved),money(remaining),progress,completedDays,missedDays,remainingDays,money(todayPlanned),money(outstanding),catchUp);
 }
 private ChallengeEntryResponse entryResponse(SavingChallenge c,ChallengeEntry e,LocalDate today){
  LocalDate scheduled=scheduledDate(c,e.getDayNumber());
  return new ChallengeEntryResponse(e.getId(),e.getDayNumber(),scheduled,e.getSavingDate(),money(e.getPlannedAmount()),money(e.getSavedAmount()),
    money(e.getPlannedAmount().subtract(e.getSavedAmount()).max(BigDecimal.ZERO)),entryState(c,e,scheduled,today),e.getCompletedAt());
 }
 private ChallengeEntryState entryState(SavingChallenge c,ChallengeEntry e,LocalDate scheduled,LocalDate today){
  if(e.getPlannedAmount().signum()==0)return ChallengeEntryState.REST_DAY;
  if(e.getSavedAmount().compareTo(e.getPlannedAmount())>=0)return ChallengeEntryState.COMPLETED;
  if(e.getSavedAmount().signum()>0)return ChallengeEntryState.PARTIALLY_SAVED;
  if(c.getStatus()!=ChallengeStatus.ACTIVE)return ChallengeEntryState.INACTIVE;
  if(scheduled.isAfter(today))return ChallengeEntryState.UPCOMING;
  if(scheduled.equals(today))return ChallengeEntryState.DUE_TODAY;
  return ChallengeEntryState.MISSED;
 }
 private LocalDate scheduledDate(SavingChallenge c,int day){return c.getStartDate().plusDays(day-1L);}
 public AllowanceResponse allowance(Authentication a,LocalDate from,LocalDate to){
  Long uid=auth.currentUser(a.getName()).getId();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  LocalDate start=from==null?today.withDayOfMonth(1):from;
  LocalDate end=to==null?today.withDayOfMonth(today.lengthOfMonth()):to;
  if(end.isBefore(start)||today.isBefore(start)||today.isAfter(end))throw new BadRequestException("Allowance period must include today");
  int remainingDays=(int)java.time.temporal.ChronoUnit.DAYS.between(today,end.plusDays(1));
  BigDecimal periodSavings=money(contributions.sumByUserBetweenDates(uid,start,end));
  BigDecimal currentCash=money(transactions.sumByTypeThroughDate(uid,TransactionType.INCOME,today)
    .subtract(transactions.sumByTypeThroughDate(uid,TransactionType.EXPENSE,today)).add(outstandingCash.adjustment(uid)));
  BigDecimal allocated=money(contributions.sumByUserThroughDate(uid,today));
  BigDecimal available=money(currentCash.subtract(allocated));
  BigDecimal remainingBudget=BigDecimal.ZERO;
  List<Budget> applicable=budgets.findOverlapping(uid,today,today);
  boolean overall=applicable.stream().anyMatch(b->b.getCategory()==null);
  for(Budget b:applicable)if(!overall||b.getCategory()==null){
   BigDecimal spent=transactions.sumByScope(uid,TransactionType.EXPENSE,
     b.getCategory()==null?null:b.getCategory().getId(),b.getStartDate(),today);
   remainingBudget=remainingBudget.add(b.getLimitAmount().subtract(spent));
  }
  if(remainingBudget.signum()<0)remainingBudget=BigDecimal.ZERO.setScale(2);
  else remainingBudget=money(remainingBudget);
  BigDecimal spendableCash=available.max(BigDecimal.ZERO);
  BigDecimal allowance=money(remainingBudget.min(spendableCash)
    .divide(BigDecimal.valueOf(remainingDays),2,RoundingMode.HALF_UP));
  AllowanceConstraint constraint;
  if(applicable.isEmpty())constraint=AllowanceConstraint.NO_ACTIVE_BUDGET;
  else if(spendableCash.signum()==0&&remainingBudget.signum()==0)constraint=AllowanceConstraint.CASH_AND_BUDGET;
  else if(spendableCash.signum()==0)constraint=AllowanceConstraint.AVAILABLE_CASH;
  else if(remainingBudget.signum()==0)constraint=AllowanceConstraint.REMAINING_BUDGET;
  else if(spendableCash.compareTo(remainingBudget)<0)constraint=AllowanceConstraint.AVAILABLE_CASH;
  else if(spendableCash.compareTo(remainingBudget)>0)constraint=AllowanceConstraint.REMAINING_BUDGET;
  else constraint=AllowanceConstraint.CASH_AND_BUDGET;
  Map<String,Object> breakdown=new LinkedHashMap<>();
  breakdown.put("remainingBudget",remainingBudget);
  breakdown.put("currentCashBalance",currentCash);
  breakdown.put("currentAllocatedSavings",allocated);
  breakdown.put("currentAvailableCash",available);
  breakdown.put("periodSavingsContributions",periodSavings);
  breakdown.put("remainingDays",remainingDays);
  breakdown.put("limitingConstraint",constraint.name());
  breakdown.put("doubleDeductionPrevented",true);
  return new AllowanceResponse(allowance,remainingBudget,currentCash,allocated,available,periodSavings,remainingDays,constraint,breakdown);
 }
 private BigDecimal money(BigDecimal amount){return amount.setScale(2,RoundingMode.HALF_UP);}
 public List<BillResponse> billList(Authentication a){Long uid=auth.currentUser(a.getName()).getId();return bills.findByUserIdOrderByNextDueDateAsc(uid).stream().map(this::billResponse).toList();}
 public List<BillResponse> upcoming(Authentication a){Long uid=auth.currentUser(a.getName()).getId();LocalDate limit=today().plusDays(30);return bills.findByUserIdOrderByNextDueDateAsc(uid).stream().filter(b->b.isActive()&&!b.getNextDueDate().isAfter(limit)).map(this::billResponse).toList();}
 public List<BillResponse> overdue(Authentication a){Long uid=auth.currentUser(a.getName()).getId();return bills.findByUserIdOrderByNextDueDateAsc(uid).stream().filter(b->b.isActive()&&b.getNextDueDate().isBefore(today())).map(this::billResponse).toList();}
 private BillResponse billResponse(RecurringBill b){
  LocalDate today=today(),due=b.getNextDueDate();
  BillDueStatus status=!b.isActive()?BillDueStatus.INACTIVE:due.isBefore(today)?BillDueStatus.OVERDUE:due.equals(today)?BillDueStatus.DUE_TODAY:BillDueStatus.UPCOMING;
  int daysUntil=due.isBefore(today)?0:Math.toIntExact(java.time.temporal.ChronoUnit.DAYS.between(today,due));
  int daysOverdue=due.isBefore(today)?Math.toIntExact(java.time.temporal.ChronoUnit.DAYS.between(due,today)):0;
  return new BillResponse(b.getId(),b.getName(),money(b.getAmount()),b.getFrequency(),due,b.getReminderDays(),b.isActive(),b.getCategory().getId(),status,daysUntil,daysOverdue);
 }
 private LocalDate today(){return LocalDate.now(ZoneId.of("Asia/Kolkata"));}
 @Transactional public BillResponse createBill(Authentication a,BillRequest r){User u=auth.currentUser(a.getName());Category c=expenseCategory(r.categoryId(),u.getId());RecurringBill b=new RecurringBill();b.setUser(u);b.setCategory(c);b.setName(r.name());b.setAmount(money(r.amount()));b.setFrequency(r.frequency());b.setNextDueDate(r.nextDueDate());b.setReminderDays(r.reminderDays());b.setActive(r.active());bills.save(b);return billResponse(b);}
 @Transactional public BillResponse updateBill(Authentication a,Long id,BillRequest r){Long uid=auth.currentUser(a.getName()).getId();RecurringBill b=bills.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Bill not found"));b.setName(r.name());b.setAmount(money(r.amount()));b.setFrequency(r.frequency());b.setNextDueDate(r.nextDueDate());b.setReminderDays(r.reminderDays());b.setActive(r.active());b.setCategory(expenseCategory(r.categoryId(),uid));bills.save(b);return billResponse(b);}
 @Transactional public void deleteBill(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();RecurringBill b=bills.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Bill not found"));b.setActive(false);bills.save(b);}
 @Transactional public BillResponse payBill(Authentication a,Long id,BillPaymentRequest r){
  User u=auth.currentUser(a.getName());RecurringBill b=bills.lockForPayment(id,u.getId()).orElseThrow(()->new ResourceNotFoundException("Bill not found"));
  if(billPayments.findByBillIdAndDueDate(id,r.dueDate()).isPresent())throw new DuplicateResourceException("Payment already recorded for this billing occurrence");
  if(!b.isActive()||!r.dueDate().equals(b.getNextDueDate()))throw new BadRequestException("Select the current unpaid occurrence");
  Transaction t=new Transaction();t.setUser(u);t.setCategory(b.getCategory());t.setType(TransactionType.EXPENSE);t.setAmount(money(b.getAmount()));t.setDescription("Bill payment: "+b.getName());t.setTransactionDate(today());transactions.save(t);
  BillPayment p=new BillPayment();p.setBill(b);p.setTransaction(t);p.setDueDate(r.dueDate());billPayments.save(p);
  b.setNextDueDate(nextDate(r.dueDate(),b.getFrequency()));bills.save(b);return billResponse(b);
 }
 @Transactional(readOnly=true) public List<BillPaymentResponse> billPaymentHistory(Authentication a,Long id){
  Long uid=auth.currentUser(a.getName()).getId();bills.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Bill not found"));
  return billPayments.findByBillIdOrderByDueDateDesc(id).stream().map(p->new BillPaymentResponse(p.getId(),p.getDueDate(),p.getTransaction().getTransactionDate(),money(p.getTransaction().getAmount()),p.getCreatedAt(),p.getTransaction().getId())).toList();
 }
 private LocalDate nextDate(LocalDate d,BillFrequency f){return switch(f){case WEEKLY->d.plusWeeks(1);case MONTHLY->d.plusMonths(1);case QUARTERLY->d.plusMonths(3);case YEARLY->d.plusYears(1);};}
 public List<SplitResponse> splitList(Authentication a){Long uid=auth.currentUser(a.getName()).getId();List<SplitExpense> rows=splits.findByUserIdOrderByExpenseDateDesc(uid);if(rows.isEmpty())return List.of();List<Long> ids=rows.stream().map(SplitExpense::getId).toList();List<SplitParticipant> people=participants.findBySplitExpenseIds(ids);Map<Long,List<SplitParticipant>> bySplit=new HashMap<>();for(SplitParticipant person:people)bySplit.computeIfAbsent(person.getSplitExpense().getId(),key->new ArrayList<>()).add(person);List<Long> participantIds=people.stream().map(SplitParticipant::getId).toList();Map<Long,BigDecimal> paid=new HashMap<>();if(!participantIds.isEmpty())for(Object[] row:settlements.sumByParticipantIds(participantIds))paid.put((Long)row[0],(BigDecimal)row[1]);return rows.stream().map(split->splitResponse(split,bySplit.getOrDefault(split.getId(),List.of()),paid)).toList();}
 public SplitResponse getSplit(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();return splitResponse(splits.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Split expense not found")));}
 @Transactional public SplitResponse createSplit(Authentication a,SplitRequest r){User u=auth.currentUser(a.getName());Category c=expenseCategory(r.categoryId(),u.getId());if(r.totalAmount().compareTo(BigDecimal.ZERO)<=0)throw new BadRequestException("Total amount must be positive");BigDecimal participantTotal=BigDecimal.ZERO;for(com.rupeeflow.backend.dto.request.AdvancedDtos.SplitParticipantRequest p:r.participants())participantTotal=participantTotal.add(p.shareAmount()==null?BigDecimal.ZERO:p.shareAmount());BigDecimal owner=r.ownerShare();if(owner==null)owner=r.totalAmount().subtract(participantTotal);if(r.splitType()==SplitType.EQUAL){BigDecimal shares=r.totalAmount().divide(BigDecimal.valueOf(r.participants().size()+1),2,RoundingMode.HALF_UP);owner=r.totalAmount().subtract(shares.multiply(BigDecimal.valueOf(r.participants().size())));participantTotal=shares.multiply(BigDecimal.valueOf(r.participants().size()));}if(r.splitType()!=SplitType.EQUAL && r.participants().stream().anyMatch(p->p.shareAmount()==null))throw new BadRequestException("Enter a share for each participant");if(owner.signum()<0||participantTotal.add(owner).compareTo(r.totalAmount())!=0)throw new BadRequestException("Owner and participant shares must equal total amount");Transaction t=new Transaction();t.setUser(u);t.setCategory(c);t.setType(TransactionType.EXPENSE);t.setAmount(r.totalAmount());t.setDescription("Split expense: "+r.title());t.setTransactionDate(r.expenseDate());transactions.save(t);SplitExpense s=new SplitExpense();s.setUser(u);s.setTransaction(t);s.setTitle(r.title());s.setTotalAmount(r.totalAmount().setScale(2,RoundingMode.HALF_UP));s.setOwnerShare(owner.setScale(2,RoundingMode.HALF_UP));s.setSplitType(r.splitType());s.setExpenseDate(r.expenseDate());splits.save(s);for(com.rupeeflow.backend.dto.request.AdvancedDtos.SplitParticipantRequest p:r.participants()){SplitParticipant sp=new SplitParticipant();sp.setSplitExpense(s);sp.setParticipantName(p.participantName());BigDecimal share=r.splitType()==SplitType.EQUAL?r.totalAmount().divide(BigDecimal.valueOf(r.participants().size()+1),2,RoundingMode.HALF_UP):p.shareAmount();sp.setShareAmount(share.setScale(2,RoundingMode.HALF_UP));participants.save(sp);}return splitResponse(s);}
 @Transactional public SplitResponse updateSplit(Authentication a,Long id,SplitRequest r){Long uid=auth.currentUser(a.getName()).getId();SplitExpense s=splits.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Split expense not found"));s.setTitle(r.title());s.setExpenseDate(r.expenseDate());splits.save(s);return splitResponse(s);}
 @Transactional public void deleteSplit(Authentication a,Long id){
  Long uid=auth.currentUser(a.getName()).getId();
  SplitExpense s=splits.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Split expense not found"));
  List<SplitParticipant> splitParticipants=participants.lockAllBySplitExpenseId(id);
  if(splitParticipants.stream().anyMatch(p->settlements.findFirstByParticipantIdOrderByIdAsc(p.getId()).isPresent()))
   throw new DuplicateResourceException("A split with settlement history cannot be deleted");
  participants.deleteAll(splitParticipants);
  splits.delete(s);
 }
 @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED) public SettlementResponse settle(Authentication a,Long splitId,Long participantId,SettlementRequest r){Long uid=auth.currentUser(a.getName()).getId();splits.findByIdAndUserId(splitId,uid).orElseThrow(()->new ResourceNotFoundException("Split expense not found"));SplitParticipant p=participants.findByIdAndSplitExpenseId(participantId,splitId).orElseThrow(()->new ResourceNotFoundException("Participant not found"));BigDecimal paid=settlements.sumByParticipant(participantId);if(paid.add(r.amount()).compareTo(p.getShareAmount())>0)throw new BadRequestException("Repayment exceeds participant pending amount");if(settlements.existsByParticipantIdAndAmountAndSettlementDateAndNote(participantId,r.amount(),r.settlementDate(),r.note()))throw new DuplicateResourceException("An identical settlement already exists");Category reimbursement=categories.findByActiveTrueAndUserIdIsNull().stream().filter(c->c.getName().equalsIgnoreCase("Reimbursement")).findFirst().orElseThrow(()->new BadRequestException("Reimbursement category is missing"));Transaction t=new Transaction();t.setUser(auth.currentUser(a.getName()));t.setCategory(reimbursement);t.setType(TransactionType.INCOME);t.setAmount(r.amount().setScale(2,RoundingMode.HALF_UP));t.setDescription("Split reimbursement: "+p.getParticipantName());t.setTransactionDate(r.settlementDate());transactions.save(t);SplitSettlement s=new SplitSettlement();s.setParticipant(p);s.setTransaction(t);s.setAmount(r.amount().setScale(2,RoundingMode.HALF_UP));s.setSettlementDate(r.settlementDate());s.setNote(r.note());settlements.save(s);return new SettlementResponse(s.getId(),splitId,participantId,t.getId(),s.getAmount(),s.getSettlementDate(),p.getShareAmount().subtract(paid).subtract(s.getAmount()));}
 private SplitResponse splitResponse(SplitExpense s){List<SplitParticipant> people=participants.findBySplitExpenseId(s.getId());List<Long> ids=people.stream().map(SplitParticipant::getId).toList();Map<Long,BigDecimal> paid=new HashMap<>();if(!ids.isEmpty())for(Object[] row:settlements.sumByParticipantIds(ids))paid.put((Long)row[0],(BigDecimal)row[1]);return splitResponse(s,people,paid);}
 private SplitResponse splitResponse(SplitExpense s,List<SplitParticipant> people,Map<Long,BigDecimal> paidById){List<ParticipantResponse> ps=new ArrayList<>();for(SplitParticipant p:people){BigDecimal paid=paidById.getOrDefault(p.getId(),BigDecimal.ZERO);BigDecimal pending=p.getShareAmount().subtract(paid);if(pending.signum()<0)pending=BigDecimal.ZERO;ps.add(new ParticipantResponse(p.getId(),p.getParticipantName(),p.getShareAmount(),paid,pending));}return new SplitResponse(s.getId(),s.getTitle(),s.getTotalAmount(),s.getOwnerShare(),s.getSplitType(),s.getExpenseDate(),ps);}
 public List<NotificationResponse> notifications(Authentication a){Long uid=auth.currentUser(a.getName()).getId();return notifications.findByUserIdOrderByCreatedAtDesc(uid).stream().map(n->new NotificationResponse(n.getId(),n.getTitle(),n.getMessage(),n.getType(),n.isRead(),n.getCreatedAt(),notificationLink(n.getType()))).toList();}
 private String notificationLink(NotificationType type){return switch(type){case BUDGET->"/budgets";case BILL->"/bills";case SAVINGS->"/savings";case SYSTEM->"/notifications";};}
 @Transactional public void readNotification(Authentication a,Long id){Long uid=auth.currentUser(a.getName()).getId();Notification n=notifications.findByIdAndUserId(id,uid).orElseThrow(()->new ResourceNotFoundException("Notification not found"));n.setRead(true);n.setReadAt(LocalDateTime.now(ZoneId.of("Asia/Kolkata")));notifications.save(n);}
 @Transactional public void readAll(Authentication a){Long uid=auth.currentUser(a.getName()).getId();LocalDateTime now=LocalDateTime.now(ZoneId.of("Asia/Kolkata"));List<Notification> unread=notifications.findByUserIdAndReadFalse(uid);for(Notification n:unread){n.setRead(true);n.setReadAt(now);}notifications.saveAll(unread);}
}
