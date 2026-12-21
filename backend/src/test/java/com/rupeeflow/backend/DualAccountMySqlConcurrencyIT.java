package com.rupeeflow.backend;

import com.rupeeflow.backend.dto.request.AuthDtos.ChangePasswordRequest;
import com.rupeeflow.backend.entity.User;
import com.rupeeflow.backend.enums.AccountStatus;
import com.rupeeflow.backend.enums.Role;
import com.rupeeflow.backend.repository.*;
import com.rupeeflow.backend.dto.request.AuthDtos.RegisterRequest;
import com.rupeeflow.backend.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Locale;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Opt-in integration checks; target must be a disposable, isolated MySQL test database. */
@ActiveProfiles("mysql-test")
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@TestPropertySource(properties={"spring.datasource.url=jdbc:mysql://localhost:${RF_TEST_PORT:3306}/rupeeflow_test","spring.datasource.username=rupeeflow_test_user"})
@ContextConfiguration(initializers=DualAccountMySqlConcurrencyIT.ConnectionPreflight.class)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.MOCK, properties={
 "spring.jpa.hibernate.ddl-auto=validate","spring.sql.init.mode=never","rupeeflow.scheduler.enabled=false"})
class DualAccountMySqlConcurrencyIT {
 public static class ConnectionPreflight implements ApplicationContextInitializer<ConfigurableApplicationContext> {
  @Override public void initialize(ConfigurableApplicationContext context){Phase9MySqlIT.ConnectionPreflight.checkForPhase123(context.getEnvironment());}
 }
 @Autowired JdbcTemplate jdbc;
 @Autowired UserRepository users;
 @Autowired EmailOperationLockRepository emailLocks;
 @Autowired AuthService auth;
 @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
 @Autowired PlatformTransactionManager txManager;
 @Autowired Environment env;
 private final Set<String> fixtureEmails=ConcurrentHashMap.newKeySet();

 private void requireIsolatedTarget(){
  String url=env.getProperty("spring.datasource.url","");
  String db=jdbc.queryForObject("SELECT DATABASE()",String.class);
  String current=jdbc.queryForObject("SELECT CURRENT_USER()",String.class);
  assertEquals(Phase9MySqlIT.ConnectionPreflight.expectedUrl(),url,"JDBC URL must exactly target the dedicated test database");
  assertEquals("rupeeflow_test",db,"Connected database guard");
  assertEquals("rupeeflow_test_user",current.split("@",2)[0],"Dedicated test DB account required");
 }
 private void stopPool(ExecutorService pool){
  pool.shutdown();
  try {if(!pool.awaitTermination(30,TimeUnit.SECONDS)){pool.shutdownNow();if(!pool.awaitTermination(10,TimeUnit.SECONDS))throw new IllegalStateException("Synthetic concurrency workers did not stop before cleanup");}}
  catch(InterruptedException interrupted){pool.shutdownNow();Thread.currentThread().interrupt();throw new IllegalStateException("Interrupted while stopping synthetic concurrency workers");}
 }
 private User fixture(String email,Role role,String password){fixtureEmails.add(email.toLowerCase(Locale.ROOT));User u=new User();u.setEmail(email);u.setEmailNormalized(email.trim().toLowerCase(Locale.ROOT));u.setFullName("Synthetic concurrency fixture");u.setRole(role);u.setStatus(AccountStatus.ACTIVE);u.setPasswordHash(encoder.encode(password));return users.saveAndFlush(u);}

 @AfterEach void cleanupSyntheticAccounts(){
  requireIsolatedTarget();
  for(String email:fixtureEmails){
   var ids=jdbc.queryForList("SELECT id FROM users WHERE email_normalized=?",Long.class,email);
   for(Long id:ids){jdbc.update("DELETE FROM password_reset_tokens WHERE user_id=?",id);jdbc.update("DELETE FROM refresh_tokens WHERE user_id=?",id);jdbc.update("DELETE FROM users WHERE id=?",id);}
   jdbc.update("DELETE FROM email_operation_locks WHERE email_normalized=?",email);
  }
  fixtureEmails.clear();
 }

 @Test void concurrentCounterpartPasswordChangesCannotConverge()throws Exception {
  requireIsolatedTarget();
  String email=UUID.randomUUID()+"@example.test", p1=UUID.randomUUID().toString(),p2=UUID.randomUUID().toString(),same=UUID.randomUUID().toString();
  User user=fixture(email,Role.USER,p1),admin=fixture(email,Role.ADMIN,p2);
  ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch ready=new CountDownLatch(2),start=new CountDownLatch(1);
  try {
   Future<Boolean> a=pool.submit(()->change(ready,start,user.getId(),p1,same));
   Future<Boolean> b=pool.submit(()->change(ready,start,admin.getId(),p2,same));
   assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();
   boolean first=a.get(30,TimeUnit.SECONDS),second=b.get(30,TimeUnit.SECONDS);
   assertNotEquals(first,second,"Exactly one counterpart password change can claim the candidate password");
   User freshUser=users.findById(user.getId()).orElseThrow(),freshAdmin=users.findById(admin.getId()).orElseThrow();
   assertFalse(encoder.matches(same,freshUser.getPasswordHash())&&encoder.matches(same,freshAdmin.getPasswordHash()));
   assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM email_operation_locks WHERE email_normalized=?",Integer.class,email.toLowerCase(Locale.ROOT)));
  } finally {start.countDown();stopPool(pool);}
 }

 private boolean change(CountDownLatch ready,CountDownLatch start,long id,String current,String next)throws Exception {
  ready.countDown();if(!start.await(10,TimeUnit.SECONDS))throw new IllegalStateException("start gate timeout");
  try {auth.changePassword(id,new ChangePasswordRequest(current,next));return true;}
  catch(com.rupeeflow.backend.exception.BadRequestException expectedConflict){return false;}
 }

 @Test void emailLockPersistsAfterRollbackAndSerializesAcrossTransactions(){
  requireIsolatedTarget();
  String email=UUID.randomUUID()+"@example.test";
  fixtureEmails.add(email.toLowerCase(Locale.ROOT));
  try {new TransactionTemplate(txManager).execute(status->{emailLocks.ensure(email);emailLocks.lock(email);status.setRollbackOnly();return null;});}
  catch(RuntimeException failure){fail("Rollback of guarded transaction should complete",failure);}
  Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM email_operation_locks WHERE email_normalized=?",Integer.class,email);
  assertEquals(0,count,"New lock row insertion rolls back with the operation; next caller recreates it safely");
  new TransactionTemplate(txManager).executeWithoutResult(status->{emailLocks.ensure(email);assertNotNull(emailLocks.lock(email));});
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM email_operation_locks WHERE email_normalized=?",Integer.class,email));
 }

 @Test void registrationAndPasswordChangesShareTheSameCrossInstanceEmailLock()throws Exception {
  requireIsolatedTarget();
  String email=UUID.randomUUID()+"@example.test", adminPassword=UUID.randomUUID().toString(),same=UUID.randomUUID().toString();
  fixtureEmails.add(email.toLowerCase(Locale.ROOT));
  fixture(email,Role.ADMIN,adminPassword);
  ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch go=new CountDownLatch(1);
  try {
   Future<Boolean> registration=pool.submit(()->{go.await();try{auth.register(new RegisterRequest("Synthetic",email,same));return true;}catch(com.rupeeflow.backend.exception.DuplicateResourceException conflict){return false;}});
   Future<Boolean> adminChange=pool.submit(()->{go.await();try{auth.changePassword(users.findByEmailNormalizedAndRole(email.toLowerCase(Locale.ROOT),Role.ADMIN).orElseThrow().getId(),new ChangePasswordRequest(adminPassword,same));return true;}catch(com.rupeeflow.backend.exception.BadRequestException conflict){return false;}});
   go.countDown();assertNotEquals(registration.get(30,TimeUnit.SECONDS),adminChange.get(30,TimeUnit.SECONDS));
   User u=users.findByEmailNormalizedAndRole(email.toLowerCase(Locale.ROOT),Role.USER).orElse(null);
   User a=users.findByEmailNormalizedAndRole(email.toLowerCase(Locale.ROOT),Role.ADMIN).orElseThrow();
   assertFalse(u!=null&&encoder.matches(same,u.getPasswordHash())&&encoder.matches(same,a.getPasswordHash()));
  } finally {go.countDown();stopPool(pool);}
 }
}
