package com.rupeeflow.backend.entity;
import jakarta.persistence.*; import java.time.LocalDateTime;
@Entity @Table(name="password_reset_tokens")
public class PasswordResetToken {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @Column(name="token_hash",nullable=false,unique=true,length=255) private String tokenHash;
 @Column(name="expires_at",nullable=false) private LocalDateTime expiresAt;
 @Column(name="used_at") private LocalDateTime usedAt;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt;
 @PrePersist void onCreate(){createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
 public String getTokenHash(){return tokenHash;} public void setTokenHash(String v){tokenHash=v;} public LocalDateTime getExpiresAt(){return expiresAt;} public void setExpiresAt(LocalDateTime v){expiresAt=v;}
 public LocalDateTime getUsedAt(){return usedAt;} public void setUsedAt(LocalDateTime v){usedAt=v;} public LocalDateTime getCreatedAt(){return createdAt;}
}
