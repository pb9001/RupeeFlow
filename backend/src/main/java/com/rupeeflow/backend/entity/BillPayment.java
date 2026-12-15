package com.rupeeflow.backend.entity;
import jakarta.persistence.*; import java.time.*;
@Entity @Table(name="bill_payments")
public class BillPayment {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="bill_id",nullable=false) private RecurringBill bill;
 @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="transaction_id",nullable=false,unique=true) private Transaction transaction;
 @Column(name="due_date",nullable=false) private LocalDate dueDate; @Column(nullable=false,updatable=false) private LocalDateTime createdAt;
 @PrePersist void onCreate(){createdAt=LocalDateTime.now(ZoneId.of("Asia/Kolkata"));}
 public Long getId(){return id;} public void setId(Long v){id=v;} public RecurringBill getBill(){return bill;} public void setBill(RecurringBill v){bill=v;}
 public Transaction getTransaction(){return transaction;} public void setTransaction(Transaction v){transaction=v;} public LocalDate getDueDate(){return dueDate;} public void setDueDate(LocalDate v){dueDate=v;} public LocalDateTime getCreatedAt(){return createdAt;}
}
