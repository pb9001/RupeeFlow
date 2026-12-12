package com.rupeeflow.backend.entity;
import com.rupeeflow.backend.enums.TransactionType; import jakarta.persistence.*; import java.math.BigDecimal; import java.time.LocalDate; import java.time.LocalDateTime;
@Entity @Table(name="transactions",indexes={@Index(name="idx_tx_user_date",columnList="user_id,transaction_date"),@Index(name="idx_tx_user_category_date",columnList="user_id,category_id,transaction_date")})
public class Transaction {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="category_id",nullable=false) private Category category;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="income_source_id") private IncomeSource incomeSource;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=10) private TransactionType type;
 @Column(nullable=false,precision=15,scale=2) private BigDecimal amount;
 @Column(length=255) private String description;
 @Column(name="transaction_date",nullable=false) private LocalDate transactionDate;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(nullable=false) private LocalDateTime updatedAt;
 @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
 public Category getCategory(){return category;} public void setCategory(Category v){category=v;} public IncomeSource getIncomeSource(){return incomeSource;} public void setIncomeSource(IncomeSource v){incomeSource=v;}
 public TransactionType getType(){return type;} public void setType(TransactionType v){type=v;} public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal v){amount=v;}
 public String getDescription(){return description;} public void setDescription(String v){description=v;} public LocalDate getTransactionDate(){return transactionDate;} public void setTransactionDate(LocalDate v){transactionDate=v;}
 public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
