package com.rupeeflow.backend.entity;
import com.rupeeflow.backend.enums.BillFrequency; import jakarta.persistence.*; import java.math.BigDecimal; import java.time.*;
@Entity @Table(name="recurring_bills")
public class RecurringBill {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="category_id",nullable=false) private Category category;
 @Column(nullable=false,length=100) private String name; @Column(nullable=false,precision=15,scale=2) private BigDecimal amount;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private BillFrequency frequency;
 @Column(name="next_due_date",nullable=false) private LocalDate nextDueDate; @Column(name="reminder_days",nullable=false) private Integer reminderDays=3;
 @Column(name="is_active",nullable=false) private boolean active=true;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(nullable=false) private LocalDateTime updatedAt;
 @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;} public Category getCategory(){return category;} public void setCategory(Category v){category=v;}
 public String getName(){return name;} public void setName(String v){name=v;} public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal v){amount=v;}
 public BillFrequency getFrequency(){return frequency;} public void setFrequency(BillFrequency v){frequency=v;} public LocalDate getNextDueDate(){return nextDueDate;} public void setNextDueDate(LocalDate v){nextDueDate=v;}
 public Integer getReminderDays(){return reminderDays;} public void setReminderDays(Integer v){reminderDays=v;} public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
 public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
