package com.rupeeflow.backend.entity;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.LocalDate; import java.time.LocalDateTime;
@Entity @Table(name="savings_contributions")
public class SavingsContribution {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="goal_id",nullable=false) private SavingsGoal goal;
 @Column(nullable=false,precision=15,scale=2) private BigDecimal amount; @Column(name="contribution_date",nullable=false) private LocalDate contributionDate;
 @Column(length=255) private String note; @Column(nullable=false,updatable=false) private LocalDateTime createdAt;
 @PrePersist void onCreate(){createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public SavingsGoal getGoal(){return goal;} public void setGoal(SavingsGoal v){goal=v;}
 public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal v){amount=v;} public LocalDate getContributionDate(){return contributionDate;} public void setContributionDate(LocalDate v){contributionDate=v;}
 public String getNote(){return note;} public void setNote(String v){note=v;} public LocalDateTime getCreatedAt(){return createdAt;}
}
