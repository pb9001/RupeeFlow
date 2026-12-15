package com.rupeeflow.backend.entity;
import com.rupeeflow.backend.enums.NotificationType; import jakarta.persistence.*; import java.time.LocalDateTime;
@Entity @Table(name="notifications")
public class Notification {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
 @Column(nullable=false,length=150) private String title; @Column(nullable=false,columnDefinition="TEXT") private String message;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) private NotificationType type;
 @Column(name="is_read",nullable=false) private boolean read;
 @Column(name="deduplication_key",length=150) private String deduplicationKey;
 @Column(nullable=false,updatable=false) private LocalDateTime createdAt; @Column(name="read_at") private LocalDateTime readAt;
 @PrePersist void onCreate(){createdAt=LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"));}
 public Long getId(){return id;} public void setId(Long v){id=v;} public User getUser(){return user;} public void setUser(User v){user=v;}
 public String getTitle(){return title;} public void setTitle(String v){title=v;} public String getMessage(){return message;} public void setMessage(String v){message=v;}
 public NotificationType getType(){return type;} public void setType(NotificationType v){type=v;} public boolean isRead(){return read;} public void setRead(boolean v){read=v;}
 public String getDeduplicationKey(){return deduplicationKey;} public void setDeduplicationKey(String v){deduplicationKey=v;} public LocalDateTime getCreatedAt(){return createdAt;} public LocalDateTime getReadAt(){return readAt;} public void setReadAt(LocalDateTime v){readAt=v;}
}
