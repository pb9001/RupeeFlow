package com.rupeeflow.backend.entity;
import com.rupeeflow.backend.enums.SplitType; import jakarta.persistence.*; import java.math.BigDecimal; import java.time.*;
@Entity @Table(name="split_expenses")
public class SplitExpense {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="transaction_id",unique=true) private Transaction transaction;
 @Column(nullable=false,length=100) private String title;
 @Column(name="total_amount",nullable=false,precision=15,scale=2) private BigDecimal totalAmount;
 @Column(name="owner_share",nullable=false,precision=15,scale=2) private BigDecimal ownerShare;
 @Enumerated(EnumType.STRING) @Column(name="split_type",nullable=false,length=20) private SplitType splitType;
 @Column(name="expense_date",nullable=false) private LocalDate expenseDate;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(nullable=false) private LocalDateTime updatedAt;
 @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;} public Transaction getTransaction(){return transaction;} public void setTransaction(Transaction v){transaction=v;}
 public String getTitle(){return title;} public void setTitle(String v){title=v;} public BigDecimal getTotalAmount(){return totalAmount;} public void setTotalAmount(BigDecimal v){totalAmount=v;}
 public BigDecimal getOwnerShare(){return ownerShare;} public void setOwnerShare(BigDecimal v){ownerShare=v;} public SplitType getSplitType(){return splitType;} public void setSplitType(SplitType v){splitType=v;}
 public LocalDate getExpenseDate(){return expenseDate;} public void setExpenseDate(LocalDate v){expenseDate=v;} public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
