package com.rupeeflow.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="email_operation_locks")
public class EmailOperationLock {
 @Id @Column(name="email_normalized", length=255) private String emailNormalized;
 @Column(nullable=false, updatable=false) private LocalDateTime createdAt;
 @PrePersist void onCreate(){createdAt=LocalDateTime.now();}
 public EmailOperationLock(){}
 public EmailOperationLock(String email){emailNormalized=email;}
 public String getEmailNormalized(){return emailNormalized;}
}
