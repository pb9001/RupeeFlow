package com.rupeeflow.backend.scheduler;
import com.rupeeflow.backend.entity.*; import com.rupeeflow.backend.enums.NotificationType; import com.rupeeflow.backend.repository.*; import org.springframework.scheduling.annotation.Scheduled; import org.springframework.stereotype.Component; import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate; import java.time.ZoneId; import java.time.temporal.ChronoUnit;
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
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  for(Budget budget:budgets.findByStartDateLessThanEqualAndEndDateGreaterThanEqual(today,today)){
   Long uid=budget.getUser().getId();
   var spent=transactions.sumByScope(uid,com.rupeeflow.backend.enums.TransactionType.EXPENSE,
     budget.getCategory()==null?null:budget.getCategory().getId(),budget.getStartDate(),today);
   var threshold=budget.getLimitAmount().multiply(java.math.BigDecimal.valueOf(budget.getWarningPercentage(),2));
   if(spent.compareTo(budget.getLimitAmount())>0){
    String key="BUDGET_OVERSPENT_"+budget.getId()+"_"+budget.getStartDate();
    if(notifications.findByUserIdAndDeduplicationKey(uid,key).isEmpty()){
     Notification n=new Notification();n.setUser(budget.getUser());n.setType(NotificationType.BUDGET);
     n.setTitle("Budget overspent: "+budget.getName());
     n.setMessage("Recorded spending of ₹"+spent.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()
       +" exceeds the ₹"+budget.getLimitAmount().setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()
       +" limit by ₹"+spent.subtract(budget.getLimitAmount()).setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+".");
     n.setDeduplicationKey(key);notifications.save(n);
    }
    continue;
   }
   if(spent.compareTo(threshold)<0)continue;
   String key="BUDGET_WARNING_"+budget.getId()+"_"+budget.getStartDate();
   if(notifications.findByUserIdAndDeduplicationKey(uid,key).isPresent())continue;
   Notification n=new Notification();n.setUser(budget.getUser());n.setType(NotificationType.BUDGET);
   n.setTitle("Budget warning: "+budget.getName());
   n.setMessage("Recorded spending of ₹"+spent.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()
     +" reached "+budget.getWarningPercentage()+"% of the ₹"+budget.getLimitAmount().setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+" limit.");
   n.setDeduplicationKey(key);notifications.save(n);
  }
 }
 @Scheduled(cron="0 0 9 * * *",zone="Asia/Kolkata")
 @Transactional
 public void processBillReminders(){
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  for(RecurringBill b:bills.findByActiveTrueAndNextDueDateLessThanEqual(today.plusDays(60))){
   LocalDate due=b.getNextDueDate();String key,title,message;
   if(due.isBefore(today)){
    long overdueDays=ChronoUnit.DAYS.between(due,today);key="BILL_OVERDUE_"+b.getId()+"_"+due;
    title="Overdue bill: "+b.getName();
    message="This bill is overdue by "+overdueDays+" day"+(overdueDays==1?"":"s")+". Due "+due+" for ₹"+b.getAmount().setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+".";
   }else if(due.equals(today)){
    key="BILL_TODAY_"+b.getId()+"_"+due;title="Bill due today: "+b.getName();
    message="Payment of ₹"+b.getAmount().setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+" is due today.";
   }else if(!due.isAfter(today.plusDays(b.getReminderDays()))){
    key="BILL_UPCOMING_"+b.getId()+"_"+due;title="Upcoming bill: "+b.getName();
    message="Due on "+due+" for ₹"+b.getAmount().setScale(2,java.math.RoundingMode.HALF_UP).toPlainString()+".";
   }else continue;
   if(notifications.findByUserIdAndDeduplicationKey(b.getUser().getId(),key).isPresent())continue;
   Notification n=new Notification();n.setUser(b.getUser());n.setTitle(title);n.setMessage(message);n.setType(NotificationType.BILL);n.setDeduplicationKey(key);notifications.save(n);
  }
 }
}
