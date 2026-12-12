package com.rupeeflow.backend.scheduler;
import com.rupeeflow.backend.entity.*; import com.rupeeflow.backend.enums.NotificationType; import com.rupeeflow.backend.repository.*; import org.springframework.scheduling.annotation.Scheduled; import org.springframework.stereotype.Component; import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
@Component
public class ReminderScheduler {
 private final RecurringBillRepository bills;private final NotificationRepository notifications;
 private final BudgetRepository budgets;
 private final TransactionRepository transactions;
 public ReminderScheduler(RecurringBillRepository bills,NotificationRepository notifications,BudgetRepository budgets,TransactionRepository transactions){
  this.bills=bills;this.notifications=notifications;this.budgets=budgets;this.transactions=transactions;
 }
 @Scheduled(cron="0 0 9 * * *",zone="Asia/Kolkata")
 @Transactional
 public void processBudgetWarnings(){
  LocalDate today=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
  for(Budget budget:budgets.findByStartDateLessThanEqualAndEndDateGreaterThanEqual(today,today)){
   Long uid=budget.getUser().getId();
   String key="BUDGET_WARNING_"+budget.getId()+"_"+budget.getStartDate();
   var spent=transactions.sumByScope(uid,com.rupeeflow.backend.enums.TransactionType.EXPENSE,
     budget.getCategory()==null?null:budget.getCategory().getId(),budget.getStartDate(),today);
   var threshold=budget.getLimitAmount().multiply(java.math.BigDecimal.valueOf(budget.getWarningPercentage(),2));
   if(spent.compareTo(threshold)<0||notifications.findByUserIdAndDeduplicationKey(uid,key).isPresent())continue;
   Notification n=new Notification();n.setUser(budget.getUser());n.setType(NotificationType.BUDGET);
   n.setTitle("Budget warning: "+budget.getName());n.setMessage("Spending reached "+budget.getWarningPercentage()+"% of the budget.");
   n.setDeduplicationKey(key);notifications.save(n);
  }
 }
 @Scheduled(cron="0 0 9 * * *",zone="Asia/Kolkata")
 @Transactional
 public void processBillReminders(){
  LocalDate today=LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
  for(RecurringBill b:bills.findByActiveTrueAndNextDueDateLessThanEqual(today.plusDays(60))){
   if(b.getNextDueDate().isBefore(today))continue;
   if(!b.getNextDueDate().isAfter(today.plusDays(b.getReminderDays()))){
    String key="BILL_DUE_"+b.getId()+"_"+b.getNextDueDate();
    if(notifications.findByUserIdAndDeduplicationKey(b.getUser().getId(),key).isEmpty()){
     Notification n=new Notification();n.setUser(b.getUser());n.setTitle("Upcoming bill: "+b.getName());
     n.setMessage("Due on "+b.getNextDueDate()+" for "+b.getAmount());n.setType(NotificationType.BILL);n.setDeduplicationKey(key);notifications.save(n);
    }
   }
  }
 }
}
