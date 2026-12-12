package com.rupeeflow.backend.entity;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.*;
@Entity @Table(name="split_settlements")
public class SplitSettlement {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="participant_id",nullable=false) private SplitParticipant participant;
 @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="transaction_id",nullable=false,unique=true) private Transaction transaction;
 @Column(nullable=false,precision=15,scale=2) private BigDecimal amount; @Column(name="settlement_date",nullable=false) private LocalDate settlementDate;
 @Column(length=255) private String note; @Column(nullable=false,updatable=false) private LocalDateTime createdAt;
 @PrePersist void onCreate(){createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public SplitParticipant getParticipant(){return participant;} public void setParticipant(SplitParticipant v){participant=v;}
 public Transaction getTransaction(){return transaction;} public void setTransaction(Transaction v){transaction=v;} public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal v){amount=v;}
 public LocalDate getSettlementDate(){return settlementDate;} public void setSettlementDate(LocalDate v){settlementDate=v;} public String getNote(){return note;} public void setNote(String v){note=v;} public LocalDateTime getCreatedAt(){return createdAt;}
}
