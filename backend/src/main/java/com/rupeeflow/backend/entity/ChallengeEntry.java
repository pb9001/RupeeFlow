package com.rupeeflow.backend.entity;
import jakarta.persistence.*; import java.math.BigDecimal; import java.time.LocalDate; import java.time.LocalDateTime;
@Entity @Table(name="challenge_entries")
public class ChallengeEntry {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="challenge_id",nullable=false) private SavingChallenge challenge;
 @Column(name="day_number",nullable=false) private Integer dayNumber; @Column(name="saving_date",nullable=false) private LocalDate savingDate;
 @Column(name="planned_amount",nullable=false,precision=15,scale=2) private BigDecimal plannedAmount;
 @Column(name="saved_amount",nullable=false,precision=15,scale=2) private BigDecimal savedAmount;
 @Column(name="completed_at") private LocalDateTime completedAt;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(nullable=false) private LocalDateTime updatedAt;
 @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public SavingChallenge getChallenge(){return challenge;} public void setChallenge(SavingChallenge v){challenge=v;}
 public Integer getDayNumber(){return dayNumber;} public void setDayNumber(Integer v){dayNumber=v;} public LocalDate getSavingDate(){return savingDate;} public void setSavingDate(LocalDate v){savingDate=v;}
 public BigDecimal getPlannedAmount(){return plannedAmount;} public void setPlannedAmount(BigDecimal v){plannedAmount=v;} public BigDecimal getSavedAmount(){return savedAmount;} public void setSavedAmount(BigDecimal v){savedAmount=v;}
 public LocalDateTime getCompletedAt(){return completedAt;} public void setCompletedAt(LocalDateTime v){completedAt=v;} public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
