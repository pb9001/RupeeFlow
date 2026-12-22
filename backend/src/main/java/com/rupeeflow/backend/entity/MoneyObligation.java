package com.rupeeflow.backend.entity;

import com.rupeeflow.backend.enums.ObligationKind;
import com.rupeeflow.backend.enums.ObligationStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name="money_obligations", indexes={@Index(name="idx_obligation_user_status_due", columnList="user_id,status,due_date")})
public class MoneyObligation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="user_id",nullable=false) private User user;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=10) private ObligationKind kind;
 @Column(name="person_name",nullable=false,length=100) private String personName;
 @Column(nullable=false,precision=15,scale=2) private BigDecimal amount;
 @Column(name="event_date",nullable=false) private LocalDate eventDate;
 @Column(name="due_date",nullable=false) private LocalDate dueDate;
 @Column(length=500) private String note;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=10) private ObligationStatus status=ObligationStatus.PENDING;
 @Column(name="settled_at") private LocalDateTime settledAt;
 @Column(name="created_at",nullable=false,updatable=false) private LocalDateTime createdAt;
 @Column(name="updated_at",nullable=false) private LocalDateTime updatedAt;
 @PrePersist void create(){createdAt=updatedAt=LocalDateTime.now();}
 @PreUpdate void update(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
 public ObligationKind getKind(){return kind;} public void setKind(ObligationKind v){kind=v;}
 public String getPersonName(){return personName;} public void setPersonName(String v){personName=v;}
 public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal v){amount=v;}
 public LocalDate getEventDate(){return eventDate;} public void setEventDate(LocalDate v){eventDate=v;}
 public LocalDate getDueDate(){return dueDate;} public void setDueDate(LocalDate v){dueDate=v;}
 public String getNote(){return note;} public void setNote(String v){note=v;}
 public ObligationStatus getStatus(){return status;} public void setStatus(ObligationStatus v){status=v;}
 public LocalDateTime getSettledAt(){return settledAt;} public void setSettledAt(LocalDateTime v){settledAt=v;}
}
