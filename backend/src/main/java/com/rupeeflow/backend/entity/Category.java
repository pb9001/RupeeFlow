package com.rupeeflow.backend.entity;
import com.rupeeflow.backend.enums.TransactionType; import jakarta.persistence.*; import java.time.LocalDateTime;
@Entity @Table(name="categories")
public class Category {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id") private User user;
 @Column(nullable=false,length=100) private String name;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=10) private TransactionType type;
 @Column(length=50) private String icon; @Column(length=7) private String color;
 @Column(name="is_active",nullable=false) private boolean active=true;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(nullable=false) private LocalDateTime updatedAt;
 @PrePersist void onCreate(){createdAt=updatedAt=LocalDateTime.now();} @PreUpdate void onUpdate(){updatedAt=LocalDateTime.now();}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
 public String getName(){return name;} public void setName(String v){name=v;} public TransactionType getType(){return type;} public void setType(TransactionType v){type=v;}
 public String getIcon(){return icon;} public void setIcon(String v){icon=v;} public String getColor(){return color;} public void setColor(String v){color=v;}
 public boolean isActive(){return active;} public void setActive(boolean v){active=v;} public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getUpdatedAt(){return updatedAt;}
}
