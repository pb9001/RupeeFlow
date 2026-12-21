package com.rupeeflow.backend.service;

import com.rupeeflow.backend.enums.*;
import com.rupeeflow.backend.exception.*;
import com.rupeeflow.backend.repository.*;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import java.util.LinkedHashMap;

@Service
public class AdminAccountService {
 private final UserRepository users;
 private final RefreshTokenRepository sessions;
 private final JdbcTemplate jdbc;
 public AdminAccountService(UserRepository users, RefreshTokenRepository sessions, JdbcTemplate jdbc) {
  this.users=users;
  this.sessions=sessions;
  this.jdbc=jdbc;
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

 private long count(String table, Long id) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE user_id=?", Long.class, id); }
 private long countJoin(String sql, Long id) { return jdbc.queryForObject(sql, Long.class, id); }
 private String mask(String email) {
  var parts=email.split("@",2); if(parts.length!=2) return "***";
  var shown=parts[0].length()<=2?parts[0].substring(0,1):parts[0].substring(0,2);
  return shown+"***@"+parts[1];
 }

 @Transactional(readOnly=true)
 @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
 public Map<String,Object> dependencyPreview(Long id) {
  var user=users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
  var financial=new LinkedHashMap<String,Long>();
  financial.put("financialProfiles",count("financial_profiles",id));
  financial.put("incomeSources",count("income_sources",id));
  financial.put("ownedCategories",count("categories",id));
  financial.put("transactions",count("transactions",id));
  financial.put("budgets",count("budgets",id));
  financial.put("savingsGoals",count("savings_goals",id));
  financial.put("savingsContributions",countJoin("SELECT COUNT(*) FROM savings_contributions c JOIN savings_goals g ON g.id=c.goal_id WHERE g.user_id=?",id));
  financial.put("savingChallenges",count("saving_challenges",id));
  financial.put("challengeEntries",countJoin("SELECT COUNT(*) FROM challenge_entries e JOIN saving_challenges c ON c.id=e.challenge_id WHERE c.user_id=?",id));
  financial.put("recurringBills",count("recurring_bills",id));
  financial.put("billPayments",countJoin("SELECT COUNT(*) FROM bill_payments p JOIN recurring_bills b ON b.id=p.bill_id WHERE b.user_id=?",id));
  financial.put("splitExpenses",count("split_expenses",id));
  financial.put("splitParticipants",countJoin("SELECT COUNT(*) FROM split_participants p JOIN split_expenses s ON s.id=p.split_expense_id WHERE s.user_id=?",id));
  financial.put("splitSettlements",countJoin("SELECT COUNT(*) FROM split_settlements s JOIN split_participants p ON p.id=s.participant_id JOIN split_expenses e ON e.id=p.split_expense_id WHERE e.user_id=?",id));
  var related=new LinkedHashMap<String,Long>();
  related.put("refreshTokens",count("refresh_tokens",id));
  related.put("passwordResetTokens",count("password_reset_tokens",id));
  related.put("notifications",count("notifications",id));
  long owned=financial.values().stream().mapToLong(Long::longValue).sum();
  return Map.of("account",Map.of("id",user.getId(),"email",mask(user.getEmail()),"role",user.getRole().name(),"fullName",user.getFullName(),"status",user.getStatus().name()),"financial",financial,"related",related,"financialOwnershipCount",owned,"deletable",owned==0);
 }

 @Transactional
 @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
 public Map<String,Object> deleteAccount(Long id, Authentication authentication) {
  Long current=Long.valueOf(authentication.getName());
  if(current.equals(id)) throw new ForbiddenException("The current Admin account cannot be deleted");
  var user=users.lockById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
  if(user.getRole()!=Role.ADMIN) throw new ForbiddenException("Only old ADMIN accounts can be removed here");
  var preview=dependencyPreview(id);
  long owned=((Number)preview.get("financialOwnershipCount")).longValue();
  if(owned!=0) throw new BadRequestException("Account owns financial data; deactivate it instead");
  users.delete(user);
  return Map.of("id",id,"deleted",true,"result","ADMIN account removed; no financial ownership was present");
 }
}
