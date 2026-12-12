package com.rupeeflow.backend.entity;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.LocalDateTime;
@Entity @Table(name="split_participants")
public class SplitParticipant {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="split_expense_id",nullable=false) private SplitExpense splitExpense;
 @Column(name="participant_name",nullable=false,length=100) private String participantName;
 @Column(name="share_amount",nullable=false,precision=15,scale=2) private BigDecimal shareAmount;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @PrePersist void onCreate(){createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public SplitExpense getSplitExpense(){return splitExpense;} public void setSplitExpense(SplitExpense v){splitExpense=v;}
 public String getParticipantName(){return participantName;} public void setParticipantName(String v){participantName=v;} public BigDecimal getShareAmount(){return shareAmount;} public void setShareAmount(BigDecimal v){shareAmount=v;} public LocalDateTime getCreatedAt(){return createdAt;}
}
