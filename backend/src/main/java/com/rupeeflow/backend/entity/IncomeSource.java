package com.rupeeflow.backend.entity;
import com.rupeeflow.backend.enums.IncomeFrequency;
import jakarta.persistence.*;
import java.math.BigDecimal; import java.time.LocalDateTime;
@Entity @Table(name="income_sources")
public class IncomeSource {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @Column(name="source_name",nullable=false,length=100) private String sourceName;
 @Column(name="expected_amount",precision=15,scale=2) private BigDecimal expectedAmount;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private IncomeFrequency frequency;
 @Column(name="is_primary",nullable=false) private boolean primary;
 @Column(name="is_active",nullable=false) private boolean active=true;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(nullable=false) private LocalDateTime updatedAt;
 @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
 public String getSourceName(){return sourceName;} public void setSourceName(String v){sourceName=v;}
 public BigDecimal getExpectedAmount(){return expectedAmount;} public void setExpectedAmount(BigDecimal v){expectedAmount=v;}
 public IncomeFrequency getFrequency(){return frequency;} public void setFrequency(IncomeFrequency v){frequency=v;}
 public boolean isPrimary(){return primary;} public void setPrimary(boolean v){primary=v;} public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
 public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
