package com.rupeeflow.backend.entity;

import com.rupeeflow.backend.enums.AccountStatus;
import com.rupeeflow.backend.enums.Role;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Locale;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_email_normalized_role", columnNames = {"email_normalized", "role"}))
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=100) private String fullName;
    @Column(nullable=false, length=255) private String email;
    @Column(name="email_normalized", nullable=false, length=255) private String emailNormalized;
    @Column(name="password_hash", nullable=false, length=255) private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private Role role = Role.USER;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private AccountStatus status = AccountStatus.ACTIVE;
    @Column(nullable=false, updatable=false) private LocalDateTime createdAt;
    @Column(nullable=false) private LocalDateTime updatedAt;

    @PrePersist void onCreate() { normalizeEmail(); createdAt = updatedAt = LocalDateTime.now(); }
    @PreUpdate void onUpdate() { normalizeEmail(); updatedAt = LocalDateTime.now(); }
    private void normalizeEmail() { if (email != null) { email = email.trim(); emailNormalized = email.toLowerCase(Locale.ROOT); } }
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public String getFullName(){return fullName;} public void setFullName(String v){fullName=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public String getEmailNormalized(){return emailNormalized;} public void setEmailNormalized(String v){emailNormalized=v;}
    public String getPasswordHash(){return passwordHash;} public void setPasswordHash(String v){passwordHash=v;}
    public Role getRole(){return role;} public void setRole(Role v){role=v;}
    public AccountStatus getStatus(){return status;} public void setStatus(AccountStatus v){status=v;}
    public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
