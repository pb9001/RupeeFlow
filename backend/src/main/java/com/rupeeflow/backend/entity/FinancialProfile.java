package com.rupeeflow.backend.entity;

import com.rupeeflow.backend.enums.Occupation;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity @Table(name="financial_profiles")
public class FinancialProfile {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id", nullable=false, unique=true) private User user;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) private Occupation occupation;
    @Column(name="custom_occupation",length=100) private String customOccupation;
    @Column(nullable=false,length=3) private String currency="INR";
    @Column(name="onboarding_completed",nullable=false) private boolean onboardingCompleted;
    @Column(nullable=false,updatable=false) private LocalDateTime createdAt;
    @Column(nullable=false) private LocalDateTime updatedAt;
    @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
    public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
    public Occupation getOccupation(){return occupation;} public void setOccupation(Occupation v){occupation=v;}
    public String getCustomOccupation(){return customOccupation;} public void setCustomOccupation(String v){customOccupation=v;}
    public String getCurrency(){return currency;} public void setCurrency(String v){currency=v;}
    public boolean isOnboardingCompleted(){return onboardingCompleted;} public void setOnboardingCompleted(boolean v){onboardingCompleted=v;}
    public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
