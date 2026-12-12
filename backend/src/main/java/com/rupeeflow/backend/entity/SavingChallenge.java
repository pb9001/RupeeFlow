package com.rupeeflow.backend.entity;
import com.rupeeflow.backend.enums.*; import jakarta.persistence.*; import java.math.BigDecimal; import java.time.LocalDate; import java.time.LocalDateTime;
@Entity @Table(name="saving_challenges")
public class SavingChallenge {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @Column(nullable=false,length=100) private String name;
 @Enumerated(EnumType.STRING) @Column(name="challenge_type",nullable=false,length=30) private ChallengeType challengeType;
 @Column(name="start_date",nullable=false) private LocalDate startDate; @Column(name="duration_days",nullable=false) private Integer durationDays;
 @Column(name="base_amount",nullable=false,precision=15,scale=2) private BigDecimal baseAmount;
 @Column(name="step_amount",nullable=false,precision=15,scale=2) private BigDecimal stepAmount;
 @Column(name="target_amount",nullable=false,precision=15,scale=2) private BigDecimal targetAmount;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private ChallengeStatus status=ChallengeStatus.ACTIVE;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(nullable=false) private LocalDateTime updatedAt;
 @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
 public String getName(){return name;} public void setName(String v){name=v;} public ChallengeType getChallengeType(){return challengeType;} public void setChallengeType(ChallengeType v){challengeType=v;}
 public LocalDate getStartDate(){return startDate;} public void setStartDate(LocalDate v){startDate=v;} public Integer getDurationDays(){return durationDays;} public void setDurationDays(Integer v){durationDays=v;}
 public BigDecimal getBaseAmount(){return baseAmount;} public void setBaseAmount(BigDecimal v){baseAmount=v;} public BigDecimal getStepAmount(){return stepAmount;} public void setStepAmount(BigDecimal v){stepAmount=v;}
 public BigDecimal getTargetAmount(){return targetAmount;} public void setTargetAmount(BigDecimal v){targetAmount=v;} public ChallengeStatus getStatus(){return status;} public void setStatus(ChallengeStatus v){status=v;}
 public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
