package com.rupeeflow.backend;

import com.rupeeflow.backend.entity.Category;
import com.rupeeflow.backend.entity.Transaction;
import com.rupeeflow.backend.entity.User;
import com.rupeeflow.backend.entity.PasswordResetToken;
import com.rupeeflow.backend.enums.Role;
import com.rupeeflow.backend.enums.TransactionType;
import com.rupeeflow.backend.repository.CategoryRepository;
import com.rupeeflow.backend.repository.TransactionRepository;
import com.rupeeflow.backend.repository.UserRepository;
import com.rupeeflow.backend.repository.RefreshTokenRepository;
import com.rupeeflow.backend.repository.PasswordResetTokenRepository;
import com.rupeeflow.backend.security.TokenHash;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
 "spring.datasource.url=jdbc:h2:mem:dual-account-qa;MODE=MySQL;NON_KEYWORDS=VALUE,MONTH,YEAR",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa",
 "spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.open-in-view=false",
 "rupeeflow.jwt.secret=0123456789abcdef0123456789abcdef","rupeeflow.browser.secure=true"})
class DualAccountAuthTests {
 @LocalServerPort int port;
 @Autowired ObjectMapper json;
 @Autowired UserRepository users;
 @Autowired CategoryRepository categories;
 @Autowired TransactionRepository transactions;
 @Autowired RefreshTokenRepository refreshTokens;
 @Autowired PasswordResetTokenRepository resetTokens;
 @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
 private final HttpClient client=HttpClient.newHttpClient();

 private HttpResponse<byte[]> call(String method,String path,String jwt,Object body)throws Exception {
  var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/"+path));
  if(jwt!=null)request.header("Authorization","Bearer "+jwt);
  request.header("Content-Type","application/json").method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)));
  return client.send(request.build(),HttpResponse.BodyHandlers.ofByteArray());
 }
 private JsonNode post(String path,Object body,int expected)throws Exception {var r=call("POST",path,null,body);assertEquals(expected,r.statusCode(),path);return r.body().length==0?json.createObjectNode():json.readTree(r.body());}
 private JsonNode get(String path,String token,int expected)throws Exception {var r=call("GET",path,token,null);assertEquals(expected,r.statusCode(),path);return r.body().length==0?json.createObjectNode():json.readTree(r.body());}
 private JsonNode requiredField(JsonNode object,String field,String context){
  assertNotNull(object,context+" response object is missing");
  assertTrue(object.hasNonNull(field),context+" response must contain field '"+field+"'");
  return object.get(field);
 }
 private String requiredText(JsonNode object,String field,String context){
  JsonNode value=requiredField(object,field,context);
  assertTrue(value.isTextual(),context+" field '"+field+"' must be text");
  return value.asString();
 }
 private long requiredLong(JsonNode object,String field,String context){
  JsonNode value=requiredField(object,field,context);
  assertTrue(value.isIntegralNumber(),context+" field '"+field+"' must be an integer");
  return value.asLong();
 }
 private Map<String,Object> registration(String email,String password){return Map.of("fullName","Synthetic dual account","email",email,"password",password);}
 private Map<String,Object> login(String email,String password,String role){return Map.of("email",email,"password",password,"role",role);}
 private Map<String,Object> refresh(JsonNode result){return Map.of("refreshToken",requiredText(result,"refreshToken","refresh token fixture"));}
 private Map<String,Object> withRole(Map<String,Object> values,String role){var result=new HashMap<>(values);result.put("role",role);return result;}
 private String email(){return UUID.randomUUID()+"@example.test";}
 private User addAdmin(String email,String password){User u=new User();u.setFullName("Synthetic admin");u.setEmail(email);u.setRole(Role.ADMIN);u.setPasswordHash(encoder.encode(password));u.setStatus(com.rupeeflow.backend.enums.AccountStatus.ACTIVE);return users.saveAndFlush(u);}

 @Test void roleSpecificAccountsLoginAndRejectCounterpartCredentials()throws Exception {
  String address=email(), userPassword=UUID.randomUUID().toString(), adminPassword=UUID.randomUUID().toString();
  var registered=post("auth/register",registration(address,userPassword),201);
  User user=users.findByEmailNormalizedAndRole(address.toLowerCase(java.util.Locale.ROOT),Role.USER).orElseThrow();
  User admin=addAdmin("  "+address.toUpperCase(java.util.Locale.ROOT)+"  ",adminPassword);
  assertTrue(registered.has("accessToken"),"registration response must include an access token");
  assertEquals(user.getId(),users.findById(user.getId()).orElseThrow().getId());
  assertNotEquals(user.getId(),admin.getId());
  assertEquals(address.toLowerCase(java.util.Locale.ROOT),user.getEmailNormalized());
  assertEquals(address.toLowerCase(java.util.Locale.ROOT),admin.getEmailNormalized());
  JsonNode userSession=post("auth/login",login(" "+address.toUpperCase(java.util.Locale.ROOT)+" ",userPassword,"USER"),200);
  JsonNode adminSession=post("auth/login",login(address,adminPassword,"ADMIN"),200);
  var claims=io.jsonwebtoken.Jwts.parser().verifyWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor("0123456789abcdef0123456789abcdef".getBytes(java.nio.charset.StandardCharsets.UTF_8))).build().parseSignedClaims(userSession.get("accessToken").asString()).getPayload();
  assertEquals(String.valueOf(user.getId()),claims.getSubject());
  assertEquals(user.getId(),claims.get("uid",Long.class));
  assertEquals("ROLE_USER",claims.get("role",String.class));
  JsonNode userDetails=get("users/me",userSession.get("accessToken").asString(),200);
  assertTrue(userDetails.hasNonNull("id"),"/users/me response must include account id; fields="+userDetails);
  assertEquals(user.getId(),userDetails.get("id").asLong());
  assertEquals("ADMIN",get("users/me",adminSession.get("accessToken").asString(),200).get("role").asString());
  post("auth/login",login(address,adminPassword,"USER"),401);
  post("auth/login",login(address,userPassword,"ADMIN"),401);
 }

 @Test void duplicateUserRegistrationAndRoleSelectionValidation()throws Exception {
  String address=email(), password=UUID.randomUUID().toString();
  post("auth/register",registration("  "+address.toUpperCase()+" ",password),201);
  var duplicate=call("POST","auth/register",null,registration(address,password+"other"));
  assertEquals(409,duplicate.statusCode());
  var missing=call("POST","auth/login",null,Map.of("email",address,"password",password));
  assertEquals(400,missing.statusCode());
  var invalid=call("POST","auth/login",null,login(address,password,"ROOT"));
  assertEquals(400,invalid.statusCode());
  JsonNode session=post("auth/login",login(address,password,"USER"),200);
  assertEquals("USER",get("users/me",session.get("accessToken").asString(),200).get("role").asString());
 }

 @Test void publicRegistrationIsAlwaysUserAndCannotReuseAdminPassword()throws Exception {
  String address=email(), secret=UUID.randomUUID().toString();
  User admin=addAdmin(address,secret);
  var attempted=call("POST","auth/register",null,withRole(registration(address,UUID.randomUUID().toString()),"ADMIN"));
  assertEquals(201,attempted.statusCode());
  User user=users.findByEmailNormalizedAndRole(address.toLowerCase(java.util.Locale.ROOT),Role.USER).orElseThrow();
  assertEquals(Role.USER,user.getRole());
  assertEquals(Role.ADMIN,users.findById(admin.getId()).orElseThrow().getRole());
  var samePassword=call("POST","auth/register",null,registration(address,secret));
  assertEquals(409,samePassword.statusCode());
 }

 @Test void passwordChangesAreAccountSpecificAndRejectCounterpartPassword()throws Exception {
  String address=email(), userPassword=UUID.randomUUID().toString(), adminPassword=UUID.randomUUID().toString();
  post("auth/register",registration(address,userPassword),201); User admin=addAdmin(address,adminPassword);
  var userLogin=post("auth/login",login(address,userPassword,"USER"),200);
  var adminLogin=post("auth/login",login(address,adminPassword,"ADMIN"),200);
  var reject=call("PATCH","auth/password",userLogin.get("accessToken").asString(),Map.of("currentPassword",userPassword,"newPassword",adminPassword));
  assertEquals(400,reject.statusCode());
  String changed=UUID.randomUUID().toString();
  var success=call("PATCH","auth/password",userLogin.get("accessToken").asString(),Map.of("currentPassword",userPassword,"newPassword",changed));
  assertEquals(204,success.statusCode());
  assertTrue(encoder.matches(adminPassword,users.findById(admin.getId()).orElseThrow().getPasswordHash()));
  post("auth/login",login(address,changed,"USER"),200);
  post("auth/login",login(address,userPassword,"USER"),401);
  post("auth/login",login(address,adminPassword,"ADMIN"),200);
 }

 @Test void roleEndpointsRemainIsolatedAndFinancialOwnershipUsesAccountId()throws Exception {
  String address=email(), userPassword=UUID.randomUUID().toString(), adminPassword=UUID.randomUUID().toString();
  post("auth/register",registration(address,userPassword),201); User user=users.findByEmailNormalizedAndRole(address.toLowerCase(),Role.USER).orElseThrow();
  User admin=addAdmin(address,adminPassword);
  var ut=post("auth/login",login(address,userPassword,"USER"),200).get("accessToken").asString();
  var at=post("auth/login",login(address,adminPassword,"ADMIN"),200).get("accessToken").asString();
  assertEquals(403,call("GET","admin/users",ut,null).statusCode());
  assertEquals(403,call("GET","transactions",at,null).statusCode());
  Category category=new Category();category.setUser(user);category.setName("Synthetic ownership");category.setType(TransactionType.EXPENSE);category.setActive(true);category=categories.saveAndFlush(category);
  Transaction transaction=new Transaction();transaction.setUser(user);transaction.setCategory(category);transaction.setType(TransactionType.EXPENSE);transaction.setAmount(new BigDecimal("12.34"));transaction.setDescription("synthetic ownership fixture");transaction.setTransactionDate(LocalDate.now());transaction=transactions.saveAndFlush(transaction);
  Long originalId=transaction.getId();Long originalOwner=transaction.getUser().getId();
  assertEquals(user.getId(),originalOwner);assertNotEquals(admin.getId(),originalOwner);
  assertEquals(200,call("GET","transactions/"+originalId,ut,null).statusCode());
  assertEquals(403,call("GET","transactions/"+originalId,at,null).statusCode());
  assertEquals(originalOwner,transactions.findById(originalId).orElseThrow().getUser().getId());
 }

 @Test void jwtIdentityMismatchesAndRefreshSessionsAreAccountBound()throws Exception {
  String address=email(), up=UUID.randomUUID().toString(), ap=UUID.randomUUID().toString();
  post("auth/register",registration(address,up),201);
  User user=users.findByEmailNormalizedAndRole(address.toLowerCase(java.util.Locale.ROOT),Role.USER).orElseThrow();
  User admin=addAdmin(address,ap);
  JsonNode us=post("auth/login",login(address,up,"USER"),200);
  JsonNode as=post("auth/login",login(address,ap,"ADMIN"),200);
  String userAccess=requiredText(us,"accessToken","USER login");
  String userRefresh=requiredText(us,"refreshToken","USER login");
  String adminAccess=requiredText(as,"accessToken","ADMIN login");
  String adminRefresh=requiredText(as,"refreshToken","ADMIN login");
  var jwtParser=io.jsonwebtoken.Jwts.parser().verifyWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor("0123456789abcdef0123456789abcdef".getBytes(java.nio.charset.StandardCharsets.UTF_8))).build();
  var userClaims=jwtParser.parseSignedClaims(userAccess).getPayload();
  var adminClaims=jwtParser.parseSignedClaims(adminAccess).getPayload();
  assertEquals(String.valueOf(user.getId()),userClaims.getSubject());
  assertEquals(user.getId(),userClaims.get("uid",Long.class));
  assertEquals("ROLE_USER",userClaims.get("role",String.class));
  assertEquals(String.valueOf(admin.getId()),adminClaims.getSubject());
  assertEquals(admin.getId(),adminClaims.get("uid",Long.class));
  assertEquals("ROLE_ADMIN",adminClaims.get("role",String.class));
  Long userSessionId=userClaims.get("sid",Long.class),adminSessionId=adminClaims.get("sid",Long.class);
  assertNotNull(userSessionId,"USER JWT must contain its refresh session id");
  assertNotNull(adminSessionId,"ADMIN JWT must contain its refresh session id");
  assertNotEquals(userSessionId,adminSessionId);
  assertEquals(user.getId(),refreshTokens.findById(userSessionId).orElseThrow().getUser().getId());
  assertEquals(admin.getId(),refreshTokens.findById(adminSessionId).orElseThrow().getUser().getId());
  assertEquals(204,call("POST","auth/logout",userAccess,Map.of("refreshToken",adminRefresh)).statusCode());
  post("auth/refresh",Map.of("refreshToken",userRefresh),200);
  post("auth/refresh",Map.of("refreshToken",adminRefresh),200);
  String key="0123456789abcdef0123456789abcdef";
  var keyBytes=io.jsonwebtoken.security.Keys.hmacShaKeyFor(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
  var signer=io.jsonwebtoken.Jwts.SIG.HS256;
  String wrongUid=io.jsonwebtoken.Jwts.builder().subject(String.valueOf(user.getId())).claim("uid",admin.getId()).claim("role","ROLE_USER").claim("sid",userSessionId).expiration(new java.util.Date(System.currentTimeMillis()+60000)).signWith(keyBytes,signer).compact();
  String wrongRole=io.jsonwebtoken.Jwts.builder().subject(String.valueOf(user.getId())).claim("uid",user.getId()).claim("role","ROLE_ADMIN").claim("sid",userSessionId).expiration(new java.util.Date(System.currentTimeMillis()+60000)).signWith(keyBytes,signer).compact();
  assertEquals(401,call("GET","users/me",wrongUid,null).statusCode());
  assertEquals(401,call("GET","users/me",wrongRole,null).statusCode());
 }

 @Test void browserAdminResetMustHashExactlyTheEnteredPassword()throws Exception {
  String address=email(), entered=" "+UUID.randomUUID()+"\u00e9 ";
  String base="http://localhost:"+port+"/api/auth/browser/";
  // The old Windows reset pipeline included its record separator in the BCrypt input.
  User admin=addAdmin(address,entered+"\r\n");
  var request=browserLogin(base," "+address.toUpperCase(java.util.Locale.ROOT)+" ",entered,"ADMIN",null);
  assertEquals(401,client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode());
  admin.setPasswordHash(encoder.encode(entered));
  users.saveAndFlush(admin);
  var accepted=client.send(request,HttpResponse.BodyHandlers.ofByteArray());
  assertEquals(200,accepted.statusCode());
  String access=requiredText(json.readTree(accepted.body()),"accessToken","browser login");
  var me=get("users/me",access,200);
  assertEquals(admin.getId().longValue(),requiredLong(me,"id","admin"));
  assertEquals("ADMIN",requiredText(me,"role","admin"));
  assertEquals(403,call("GET","profile",access,null).statusCode());
 }

 @Test void browserRoleLoginReplacesPriorCookieAndRevokesStaleAccess()throws Exception {
  String address=email(),up=UUID.randomUUID().toString(),ap=UUID.randomUUID().toString();post("auth/register",registration(address,up),201);addAdmin(address,ap);
  String base="http://localhost:"+port+"/api/auth/browser/";
  HttpRequest userReq=browserLogin(base,address,up,"USER",null);
  var ur=client.send(userReq,HttpResponse.BodyHandlers.ofByteArray());assertEquals(200,ur.statusCode());
  String oldAccess=json.readTree(ur.body()).get("accessToken").asString(),oldCookie=ur.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
  long oldSession=json.readTree(ur.body()).get("sessionId").asLong();
  HttpRequest adminReq=browserLogin(base,address,ap,"ADMIN",oldCookie);
  var ar=client.send(adminReq,HttpResponse.BodyHandlers.ofByteArray());assertEquals(200,ar.statusCode());
  String newCookie=ar.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
  assertNotEquals(oldCookie,newCookie);
  assertEquals(1,refreshTokens.findById(oldSession).orElseThrow().getRevokedAt()!=null?1:0);
  assertEquals(401,call("GET","users/me",oldAccess,null).statusCode());
  assertEquals("ADMIN",get("users/me",json.readTree(ar.body()).get("accessToken").asString(),200).get("role").asString());
 }

 private HttpRequest browserLogin(String base,String email,String password,String role,String cookie)throws Exception {
  var b=HttpRequest.newBuilder(URI.create(base+"login")).header("Content-Type","application/json").header("Origin","http://localhost:5173").header("X-RupeeFlow-Session","1");
  if(cookie!=null)b.header("Cookie",cookie);
  return b.POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(login(email,password,role)))).build();
 }

 @Test void passwordRecoveryIsRoleBoundAndTokensExpireAndCannotBeReused()throws Exception {
  String address=email(),up=UUID.randomUUID().toString(),ap=UUID.randomUUID().toString();post("auth/register",registration(address,up),201);User admin=addAdmin(address,ap);User user=users.findByEmailNormalizedAndRole(address.toLowerCase(),Role.USER).orElseThrow();
  assertEquals(200,call("POST","auth/forgot-password",null,Map.of("email",address.toUpperCase(),"role","USER")).statusCode());
  String raw=UUID.randomUUID().toString();PasswordResetToken t=new PasswordResetToken();t.setTokenHash(TokenHash.sha256(raw));t.setUser(user);t.setExpiresAt(LocalDateTime.now().plusMinutes(10));resetTokens.saveAndFlush(t);
  var reset=Map.of("token",raw,"newPassword",UUID.randomUUID().toString());
  assertEquals(200,call("POST","auth/reset-password",null,reset).statusCode());
  assertEquals(400,call("POST","auth/reset-password",null,reset).statusCode());
  assertTrue(encoder.matches(ap,users.findById(admin.getId()).orElseThrow().getPasswordHash()));
  assertEquals(200,call("POST","auth/login",null,login(address,ap,"ADMIN")).statusCode());
  String expiredRaw=UUID.randomUUID().toString();PasswordResetToken expired=new PasswordResetToken();expired.setTokenHash(TokenHash.sha256(expiredRaw));expired.setUser(user);expired.setExpiresAt(LocalDateTime.now().minusSeconds(1));resetTokens.saveAndFlush(expired);
  assertEquals(400,call("POST","auth/reset-password",null,Map.of("token",expiredRaw,"newPassword",UUID.randomUUID().toString())).statusCode());
 }

 @Test void passwordRecoverySupportsAdminAndKeepsTokensBoundToExactRoleAccount()throws Exception {
  String address="rupeeflow.auth.india@gmail.com",userPassword=UUID.randomUUID().toString(),adminPassword=UUID.randomUUID().toString();
  post("auth/register",registration(address,userPassword),201);
  User user=users.findByEmailNormalizedAndRole(address,Role.USER).orElseThrow();
  User admin=addAdmin(address,adminPassword);
  assertEquals(200,call("POST","auth/forgot-password",null,Map.of("email",address.toUpperCase(java.util.Locale.ROOT),"role","ADMIN")).statusCode());
  String adminRaw=UUID.randomUUID().toString();PasswordResetToken adminToken=new PasswordResetToken();adminToken.setTokenHash(TokenHash.sha256(adminRaw));adminToken.setUser(admin);adminToken.setExpiresAt(LocalDateTime.now().plusMinutes(10));resetTokens.saveAndFlush(adminToken);
  String replacement=UUID.randomUUID().toString();
  assertEquals(200,call("POST","auth/reset-password",null,Map.of("token",adminRaw,"newPassword",replacement)).statusCode());
  assertTrue(encoder.matches(replacement,users.findById(admin.getId()).orElseThrow().getPasswordHash()));
  assertTrue(encoder.matches(userPassword,users.findById(user.getId()).orElseThrow().getPasswordHash()));
  assertEquals(200,call("POST","auth/login",null,login(address,replacement,"ADMIN")).statusCode());
  assertEquals(200,call("POST","auth/login",null,login(address,userPassword,"USER")).statusCode());
  assertEquals(400,call("POST","auth/reset-password",null,Map.of("token",adminRaw,"newPassword",UUID.randomUUID().toString())).statusCode());
 }

 @Test void forgotPasswordIsGenericAndLooksUpOnlyRequestedRole()throws Exception {
  String address=email(),up=UUID.randomUUID().toString(),ap=UUID.randomUUID().toString();
  post("auth/register",registration(address,up),201);
  User user=users.findByEmailNormalizedAndRole(address.toLowerCase(),Role.USER).orElseThrow();
  User admin=addAdmin(address,ap);
  long before=resetTokens.count();
  var userResult=call("POST","auth/forgot-password",null,Map.of("email",address,"role","USER"));
  assertEquals(200,userResult.statusCode());
  assertEquals(before+1,resetTokens.count());
  assertEquals(user.getId(),resetTokens.findAll().stream().filter(t->t.getUser().getId().equals(user.getId())).findFirst().orElseThrow().getUser().getId());
  var adminResult=call("POST","auth/forgot-password",null,Map.of("email",address,"role","ADMIN"));
  assertEquals(200,adminResult.statusCode());
  assertEquals(before+2,resetTokens.count());
  assertTrue(resetTokens.findAll().stream().anyMatch(t->t.getUser().getId().equals(admin.getId())));
  var wrongRole=call("POST","auth/forgot-password",null,Map.of("email",email(),"role","ADMIN"));
  var known=call("POST","auth/forgot-password",null,Map.of("email",address,"role","ADMIN"));
  assertEquals(known.statusCode(),wrongRole.statusCode());
  assertEquals(json.readTree(known.body()),json.readTree(wrongRole.body()));
  long after=resetTokens.count();
  var unknown=call("POST","auth/forgot-password",null,Map.of("email",email(),"role","USER"));
  assertEquals(known.statusCode(),unknown.statusCode());
  assertEquals(json.readTree(known.body()),json.readTree(unknown.body()));
  assertEquals(after,resetTokens.count());
  String userOnlyEmail=email();post("auth/register",registration(userOnlyEmail,UUID.randomUUID().toString()),201);
  long roleBefore=resetTokens.count();
  var wrongRoleKnown=call("POST","auth/forgot-password",null,Map.of("email",userOnlyEmail,"role","ADMIN"));
  var wrongRoleUnknown=call("POST","auth/forgot-password",null,Map.of("email",email(),"role","ADMIN"));
  assertEquals(wrongRoleKnown.statusCode(),wrongRoleUnknown.statusCode());
  assertEquals(json.readTree(wrongRoleKnown.body()),json.readTree(wrongRoleUnknown.body()));
  assertEquals(roleBefore,resetTokens.count());
 }

 @Test void resetRevokesSessionsAndInvalidatesEveryOutstandingTokenForOwner()throws Exception {
  String address=email(),password=UUID.randomUUID().toString();post("auth/register",registration(address,password),201);
  User user=users.findByEmailNormalizedAndRole(address.toLowerCase(),Role.USER).orElseThrow();
  JsonNode session=post("auth/login",login(address,password,"USER"),200);
  String access=requiredText(session,"accessToken","USER session");
  String raw=UUID.randomUUID().toString(),otherRaw=UUID.randomUUID().toString();
  PasswordResetToken token=new PasswordResetToken();token.setUser(user);token.setTokenHash(TokenHash.sha256(raw));token.setExpiresAt(LocalDateTime.now().plusMinutes(10));resetTokens.saveAndFlush(token);
  PasswordResetToken other=new PasswordResetToken();other.setUser(user);other.setTokenHash(TokenHash.sha256(otherRaw));other.setExpiresAt(LocalDateTime.now().plusMinutes(10));resetTokens.saveAndFlush(other);
  String replacement=UUID.randomUUID().toString();
  assertEquals(200,call("POST","auth/reset-password",null,Map.of("token",raw,"newPassword",replacement)).statusCode());
  assertTrue(encoder.matches(replacement,users.findById(user.getId()).orElseThrow().getPasswordHash()));
  assertEquals(401,call("GET","users/me",access,null).statusCode());
  assertEquals(400,call("POST","auth/reset-password",null,Map.of("token",otherRaw,"newPassword",UUID.randomUUID().toString())).statusCode());
  assertEquals(400,call("POST","auth/reset-password",null,Map.of("token","not-a-token","newPassword",UUID.randomUUID().toString())).statusCode());
 }

}
