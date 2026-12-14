package com.rupeeflow.backend.service;

import com.rupeeflow.backend.enums.*;
import com.rupeeflow.backend.exception.*;
import com.rupeeflow.backend.repository.*;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAccountService {
 private final UserRepository users;
 private final RefreshTokenRepository sessions;
 public AdminAccountService(UserRepository users, RefreshTokenRepository sessions) {
  this.users=users;
  this.sessions=sessions;
 }
 @Transactional
 @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
 public Map<String,Object> changeStatus(Long id, AccountStatus status) {
  var user=users.lockById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
  if(user.getRole()==Role.ADMIN) throw new ForbiddenException("Administrator accounts are protected");
  user.setStatus(status);
  if(status==AccountStatus.INACTIVE) sessions.revokeAll(id,LocalDateTime.now());
  return Map.of("id",id,"status",status.name());
 }
}
