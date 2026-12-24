package com.rupeeflow.backend;

import com.rupeeflow.backend.scheduler.ReminderScheduler;
import com.rupeeflow.backend.entity.PasswordResetToken;
import com.rupeeflow.backend.repository.PasswordResetTokenRepository;
import com.rupeeflow.backend.repository.UserRepository;
import com.rupeeflow.backend.security.TokenHash;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
 "spring.datasource.url=jdbc:h2:mem:qa;MODE=MySQL;NON_KEYWORDS=VALUE,MONTH,YEAR",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa",
 "spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.open-in-view=false",
 "rupeeflow.jwt.secret=0123456789abcdef0123456789abcdef","rupeeflow.browser.secure=true"})
class BackendQaTests {
 @LocalServerPort int port;
 @Autowired ObjectMapper json;
 @Autowired ReminderScheduler scheduler;
 @Autowired org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor scheduledTasks;
 @Autowired UserRepository users;
 @Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
 @Autowired com.rupeeflow.backend.repository.CategoryRepository categories;
 @Autowired com.rupeeflow.backend.repository.RefreshTokenRepository refreshTokens;
 @Autowired PasswordResetTokenRepository resets;
 final HttpClient client=HttpClient.newHttpClient();
 final String password=UUID.randomUUID().toString();

 HttpResponse<byte[]> call(String method,String path,String jwt,Object body,int expected)throws Exception {
  var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/"+path));
  if(jwt!=null) request.header("Authorization","Bearer "+jwt);
  request.header("Content-Type","application/json").method(method,body==null?HttpRequest.BodyPublishers.noBody():
    HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)));
  var response=client.send(request.build(),HttpResponse.BodyHandlers.ofByteArray());
  assertEquals(expected,response.statusCode(),method+" "+path);
  return response;
 }
 JsonNode post(String path,String jwt,Object body,int expected)throws Exception {
  return json.readTree(call("POST",path,jwt,body,expected).body());
 }
 JsonNode get(String path,String jwt,int expected)throws Exception {
  return json.readTree(call("GET",path,jwt,null,expected).body());
 }
 String email(){return UUID.randomUUID()+"@example.test";}
 @Test void frontendShellIsPublicButApiRemainsProtected() throws Exception {
  var root=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/"))
    .GET().build();
  var rootResponse=client.send(root,HttpResponse.BodyHandlers.ofString());
  assertEquals(200,rootResponse.statusCode());
  assertTrue(rootResponse.body().contains("<div id=\"root\">"));
  var route=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/dashboard"))
    .GET().build();
  assertEquals(200,client.send(route,HttpResponse.BodyHandlers.ofString()).statusCode());
  var css=client.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/assets/test.css"))
    .GET().build(),HttpResponse.BodyHandlers.ofString());
  assertEquals(200,css.statusCode());
  assertTrue(css.headers().firstValue("Content-Type").orElse("").startsWith("text/css"));
  assertEquals(".test { color: red; }",css.body().trim());
  var javascript=client.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/assets/test.js"))
    .GET().build(),HttpResponse.BodyHandlers.ofString());
  assertEquals(200,javascript.statusCode());
  assertTrue(javascript.headers().firstValue("Content-Type").orElse("").startsWith("text/javascript"));
  assertEquals("console.log('test');",javascript.body().trim());
  var missingAsset=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/assets/missing.js"))
    .GET().build();
  assertEquals(404,client.send(missingAsset,HttpResponse.BodyHandlers.ofString()).statusCode());
  var protectedApi=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/users/me"))
    .GET().build();
  assertEquals(401,client.send(protectedApi,HttpResponse.BodyHandlers.ofString()).statusCode());
  var unknownApi=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/not-a-route"))
    .GET().build();
  assertEquals(401,client.send(unknownApi,HttpResponse.BodyHandlers.ofString()).statusCode());
 }
 Map<String,String> account(String email){return Map.of("fullName","QA user","email",email,"password",password);}
 Map<String,String> withRole(Map<String,String> fields,String role){var request=new HashMap<>(fields);request.put("role",role);return request;}
 JsonNode register(String email)throws Exception{return post("auth/register",null,account(email),201);}
 Map<String,String> refresh(JsonNode session){return Map.of("refreshToken",session.get("refreshToken").asString());}
 List<List<String>> parseCsv(String text) {
  List<List<String>> rows=new ArrayList<>();List<String> row=new ArrayList<>();StringBuilder field=new StringBuilder();boolean quoted=false;
  for(int i=0;i<text.length();i++){
   char current=text.charAt(i);
   if(quoted){
    if(current=='"'&&i+1<text.length()&&text.charAt(i+1)=='"'){field.append('"');i++;}
    else if(current=='"')quoted=false;
    else field.append(current);
   }else if(current=='"'&&field.length()==0)quoted=true;
   else if(current==','){row.add(field.toString());field.setLength(0);}
   else if(current=='\n'){row.add(field.toString());field.setLength(0);rows.add(row);row=new ArrayList<>();}
   else if(current!='\r')field.append(current);
  }
  if(field.length()>0||!row.isEmpty()){row.add(field.toString());rows.add(row);}
  return rows;
 }

 @Test void credentialsAreSaltedAndUserTextRoundTripsAsData() throws Exception {
  String first=email(), second=email();
  String label="O'Brien <Finance & QA>";
  var session=post("auth/register",null,Map.of("email",first,"password",password,"fullName",label),201);
  register(second);
  String hash=users.findByEmailNormalizedAndRole(first.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow().getPasswordHash();
  assertTrue(hash.startsWith("$2") && encoder.matches(password,hash));
  assertFalse(hash.equals(users.findByEmailNormalizedAndRole(second.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow().getPasswordHash()));
  var me=get("users/me",session.get("accessToken").asString(),200);
  assertEquals(label,me.get("fullName").asString());
  assertFalse(me.has("passwordHash") || me.has("password") || me.has("refreshToken"));
  call("POST","auth/register",null,Map.of("email",email(),"password",password,"fullName"," "),400);
 }
 @Test void sessionLifecycle()throws Exception {
  String owner=email(); var session=register(owner); String jwt=session.get("accessToken").asString();
  post("auth/register",null,account(owner),409);
  post("auth/login",null,Map.of("email",owner,"password",password,"role","USER"),200);
  for(String address:List.of(owner,email()))
   post("auth/login",null,Map.of("email",address,"password","wrong","role","USER"),401);
  assertEquals("/api/admin/users",get("admin/users",jwt,403).get("path").asString());
  assertEquals("/api/admin/users",get("admin/users",null,401).get("path").asString());
  var other=register(email());
  call("POST","auth/logout",other.get("accessToken").asString(),refresh(session),204);
  var rotated=post("auth/refresh",null,refresh(session),200);
  post("auth/refresh",null,refresh(session),401);
  call("POST","auth/logout",jwt,refresh(rotated),204);
  post("auth/refresh",null,refresh(rotated),401);
  post("auth/refresh",null,Map.of("refreshToken","invalid"),401);
  get("users/me",jwt,401);
  jwt=post("auth/login",null,withRole(account(owner),"USER"),200).get("accessToken").asString();
  call("PATCH","auth/password",jwt,Map.of("currentPassword",password,"newPassword",password+"1"),204);
  post("auth/login",null,Map.of("email",owner,"password",password,"role","USER"),401);
 }


 @Test void protectedAdministratorsAndRevokedSessions() throws Exception {
  String adminEmail=email(), secondAdminEmail=email(), memberEmail=email();
  register(adminEmail);
  var admin=users.findByEmailNormalizedAndRole(adminEmail.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow();
  admin.setRole(com.rupeeflow.backend.enums.Role.ADMIN);
  users.save(admin);
  String administrator=post("auth/login",null,withRole(account(adminEmail),"ADMIN"),200).get("accessToken").asString();
  register(secondAdminEmail);
  var secondAdmin=users.findByEmailNormalizedAndRole(secondAdminEmail.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow();
  secondAdmin.setRole(com.rupeeflow.backend.enums.Role.ADMIN);
  users.save(secondAdmin);
  String secondAdministrator=post("auth/login",null,withRole(account(secondAdminEmail),"ADMIN"),200).get("accessToken").asString();
  var fields=new HashMap<>(account(memberEmail));
  fields.put("role","ADMIN");
  fields.put("status","INACTIVE");
  var member=post("auth/register",null,fields,201);
  String token=member.get("accessToken").asString();
  var me=get("users/me",token,200);
  assertEquals("USER",me.get("role").asString());
  assertEquals("ACTIVE",me.get("status").asString());
  String status="admin/users/"+me.get("id").asLong()+"/status?status=";
  call("PATCH",status+"INACTIVE",token,null,403);
  call("PATCH","admin/users/"+admin.getId()+"/status?status=INACTIVE",administrator,null,403);
  call("PATCH","admin/users/"+secondAdmin.getId()+"/status?status=INACTIVE",administrator,null,403);
  call("PATCH","admin/users/"+admin.getId()+"/status?status=INACTIVE",secondAdministrator,null,403);
  call("DELETE","users/me",administrator,null,403);
  call("PUT","users/me",token,Map.of("fullName","Changed","email",email()),400);
  assertEquals(memberEmail,get("users/me",token,200).get("email").asString());
  var profileFields=new HashMap<String,Object>(Map.of("fullName","Changed","email",memberEmail));
  profileFields.put("role","ADMIN");
  profileFields.put("status","INACTIVE");
  var profile=json.readTree(call("PUT","users/me",token,profileFields,200).body());
  assertEquals("USER",profile.get("role").asString());
  assertEquals("ACTIVE",profile.get("status").asString());
  call("PATCH",status+"INACTIVE",administrator,null,200);
  get("users/me",token,401);
  post("auth/refresh",null,refresh(member),401);
  post("auth/login",null,withRole(account(memberEmail),"USER"),401);
  call("PATCH",status+"ACTIVE",administrator,null,200);
  get("users/me",token,401);
  post("auth/refresh",null,refresh(member),401);
  var fresh=post("auth/login",null,withRole(account(memberEmail),"USER"),200);
  String access=fresh.get("accessToken").asString();
  var passwordUser=users.findByEmailNormalizedAndRole(memberEmail.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow();
  assertFalse(password.equals(passwordUser.getPasswordHash()));
  assertTrue(encoder.matches(password,passwordUser.getPasswordHash()));
  call("PATCH","users/me/password",access,Map.of("currentPassword","wrong","newPassword",password+"2"),400);
  call("PATCH","users/me/password",access,Map.of("currentPassword",password,"newPassword",password+"2"),204);
  passwordUser=users.findByEmailNormalizedAndRole(memberEmail.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow();
  assertTrue(encoder.matches(password+"2",passwordUser.getPasswordHash()));
  assertFalse(encoder.matches(password,passwordUser.getPasswordHash()));
  get("users/me",access,401);
  post("auth/refresh",null,refresh(fresh),401);
 }

 @Test void adminCategoriesMetricsAndConcurrentDeactivation() throws Exception {
  String address=email();
  register(address);
  var admin=users.findByEmailNormalizedAndRole(address.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow();
  admin.setRole(com.rupeeflow.backend.enums.Role.ADMIN);
  users.save(admin);
  String jwt=post("auth/login",null,withRole(account(address),"ADMIN"),200).get("accessToken").asString();
  var member=register(email());
  String userToken=member.get("accessToken").asString();
  get("transactions",jwt,403);
  long baseline=get("admin/dashboard",jwt,200).get("defaultCategories").asLong();
  var fields=new HashMap<String,Object>(Map.of("name","Fixture "+UUID.randomUUID(),"type","EXPENSE","color","#13AA77","icon","wallet","active",true));
  var cat=post("admin/categories",jwt,fields,201);
  String route="admin/categories/"+cat.get("id").asLong();
  post("admin/categories",jwt,fields,409);
  fields.put("name","Edited "+UUID.randomUUID());
  call("PUT",route,jwt,fields,200);
  assertEquals(baseline+1,get("admin/statistics",jwt,200).get("defaultCategories").asLong());
  var tx=Map.of("categoryId",cat.get("id").asLong(),"description","Archived choice","amount",5,"transactionDate",LocalDate.now().toString(),"type","EXPENSE");
  long transaction=post("transactions",userToken,tx,201).get("id").asLong();
  call("DELETE",route,jwt,null,204);
  assertEquals(baseline,get("admin/dashboard",jwt,200).get("defaultCategories").asLong());
  assertEquals(fields.get("name"),get("transactions/"+transaction,userToken,200).get("categoryName").asString());
  get("admin/health",jwt,200);
  long memberId=get("users/me",userToken,200).get("id").asLong();
  var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/auth/refresh"))
   .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(refresh(member)))).build();
  var rotation=client.sendAsync(request,HttpResponse.BodyHandlers.ofByteArray());
  String status="admin/users/"+memberId+"/status?status=";
  call("PATCH",status+"INACTIVE",jwt,null,200);
  var response=rotation.get();
  assertTrue(response.statusCode()==200 || response.statusCode()==401);
  call("PATCH",status+"ACTIVE",jwt,null,200);
  get("users/me",userToken,401);
  if(response.statusCode()==200){
   var replacement=json.readTree(response.body());
   get("users/me",replacement.get("accessToken").asString(),401);
   post("auth/refresh",null,refresh(replacement),401);
  }
 }

 @Test void concurrentRotationIssuesOneReplacement() throws Exception {
  var initial=register(email());
  var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/auth/refresh"))
    .header("Content-Type","application/json")
    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(refresh(initial)))).build();
  var first=client.sendAsync(request,HttpResponse.BodyHandlers.discarding());
  var second=client.sendAsync(request,HttpResponse.BodyHandlers.discarding());
  assertEquals(Set.of(200,401),Set.of(first.get().statusCode(),second.get().statusCode()));
 }

 @Test void browserLogoutDuringRefreshInvalidatesReplacement() throws Exception {
  String endpoint="http://localhost:"+port+"/api/auth/browser/";
  var registration=HttpRequest.newBuilder(URI.create(endpoint+"register"))
   .header("Content-Type","application/json").header("Origin","http://localhost:5173")
   .header("X-RupeeFlow-Session","1")
   .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(account(email())))).build();
  var registered=client.send(registration,HttpResponse.BodyHandlers.ofByteArray());
  assertEquals(201,registered.statusCode());
  var cookie=registered.headers().firstValue("Set-Cookie").orElseThrow();
   var sessionId=json.readTree(registered.body()).get("sessionId").asLong();
  var refreshRequest=HttpRequest.newBuilder(URI.create(endpoint+"refresh"))
   .header("Origin","http://localhost:5173").header("X-RupeeFlow-Session","1")
   .header("Cookie",cookie.split(";")[0]).POST(HttpRequest.BodyPublishers.noBody()).build();
  var rotation=client.sendAsync(refreshRequest,HttpResponse.BodyHandlers.ofByteArray());
   var logoutRequest=HttpRequest.newBuilder(URI.create(endpoint+"logout?sessionId="+sessionId))
   .header("Authorization","Bearer "+json.readTree(registered.body()).get("accessToken").asString())
    .header("Origin","http://localhost:5173").header("X-RupeeFlow-Session","1")
   .header("Cookie",cookie.split(";")[0]).POST(HttpRequest.BodyPublishers.noBody()).build();
  var logout=client.sendAsync(logoutRequest,HttpResponse.BodyHandlers.discarding());
  var refreshResponse=rotation.get();
  logout.get();
  assertTrue(refreshResponse.statusCode()==200 || refreshResponse.statusCode()==401);
  if(refreshResponse.statusCode()==200){
   var replacement=json.readTree(refreshResponse.body());
   var replacementCookie=refreshResponse.headers().firstValue("Set-Cookie").orElseThrow();
   var invalid=HttpRequest.newBuilder(URI.create(endpoint+"refresh"))
    .header("Origin","http://localhost:5173").header("X-RupeeFlow-Session","1")
    .header("Cookie",replacementCookie.split(";")[0]).POST(HttpRequest.BodyPublishers.noBody()).build();
   assertEquals(401,client.send(invalid,HttpResponse.BodyHandlers.discarding()).statusCode());
   assertEquals(401,get("users/me",replacement.get("accessToken").asString(),401).get("status").asInt());
  }
 }

 @Test void browserCookieAndOriginPolicy() throws Exception {
  String endpoint="http://localhost:"+port+"/api/auth/browser/";
  var request=HttpRequest.newBuilder(URI.create(endpoint+"register")).header("Content-Type","application/json")
    .header("Origin","http://localhost:5173").header("X-RupeeFlow-Session","1")
    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(account(email())))).build();
  var response=client.send(request,HttpResponse.BodyHandlers.ofByteArray());
  assertEquals(201,response.statusCode());
  assertFalse(json.readTree(response.body()).has("refreshToken"));
  var cookie=response.headers().firstValue("Set-Cookie").orElseThrow();
  for(String flag:List.of("HttpOnly","Secure","SameSite=Strict","Path=/api/auth/browser","Max-Age="))
   assertTrue(cookie.contains(flag));
  var denied=HttpRequest.newBuilder(URI.create(endpoint+"refresh")).header("Origin","https://untrusted.invalid")
    .header("X-RupeeFlow-Session","1").header("Cookie",cookie.split(";")[0])
    .POST(HttpRequest.BodyPublishers.noBody()).build();
  assertEquals(403,client.send(denied,HttpResponse.BodyHandlers.discarding()).statusCode());
  var simple=HttpRequest.newBuilder(URI.create(endpoint+"refresh")).header("Cookie",cookie.split(";")[0])
    .POST(HttpRequest.BodyPublishers.noBody()).build();
  assertEquals(403,client.send(simple,HttpResponse.BodyHandlers.discarding()).statusCode());
  var preflight=HttpRequest.newBuilder(URI.create(endpoint+"refresh")).header("Origin","http://localhost:5173")
    .header("Access-Control-Request-Method","POST").header("Access-Control-Request-Headers","X-RupeeFlow-Session")
    .method("OPTIONS",HttpRequest.BodyPublishers.noBody()).build();
  var options=client.send(preflight,HttpResponse.BodyHandlers.discarding());
  assertEquals("http://localhost:5173",options.headers().firstValue("access-control-allow-origin").orElseThrow());
  assertEquals("true",options.headers().firstValue("access-control-allow-credentials").orElseThrow());
  var valid=HttpRequest.newBuilder(URI.create(endpoint+"refresh")).header("Origin","http://localhost:5173")
    .header("X-RupeeFlow-Session","1").header("Cookie",cookie.split(";")[0])
    .POST(HttpRequest.BodyPublishers.noBody()).build();
  var rotated=client.send(valid,HttpResponse.BodyHandlers.ofByteArray());
  assertEquals(200,rotated.statusCode());
  assertEquals(401,client.send(valid,HttpResponse.BodyHandlers.discarding()).statusCode());
  var sessionId=json.readTree(rotated.body()).get("sessionId").asLong();
  var staleLogout=HttpRequest.newBuilder(URI.create(endpoint+"logout?sessionId="+sessionId))
    .header("X-RupeeFlow-Session","1").header("Cookie",cookie.split(";")[0])
    .POST(HttpRequest.BodyPublishers.noBody());
  assertEquals(401,client.send(staleLogout.build(),HttpResponse.BodyHandlers.discarding()).statusCode());
  get("users/me",json.readTree(rotated.body()).get("accessToken").asString(),200);
  var logout=HttpRequest.newBuilder(URI.create(endpoint+"logout")).header("X-RupeeFlow-Session","1")
    .header("Cookie",rotated.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0])
    .POST(HttpRequest.BodyPublishers.noBody()).build();
  assertTrue(client.send(logout,HttpResponse.BodyHandlers.discarding()).headers().firstValue("Set-Cookie").orElseThrow().contains("Max-Age=0"));
  get("users/me",json.readTree(rotated.body()).get("accessToken").asString(),401);
 }

 @Test void recoveryLifecycle()throws Exception {
  String address=email();register(address);
  assertEquals(post("auth/forgot-password",null,Map.of("email",address,"role","USER"),200),
    post("auth/forgot-password",null,Map.of("email",email(),"role","USER"),200));
  for(boolean expired:List.of(true,false)){
   String raw=UUID.randomUUID().toString();var token=new PasswordResetToken();
   token.setTokenHash(TokenHash.sha256(raw));token.setUser(users.findByEmailNormalizedAndRole(address.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow());
   token.setExpiresAt(LocalDateTime.now().plusHours(expired?-1:1));resets.save(token);
   var body=Map.of("token",raw,"newPassword",password+"2");
   call("POST","auth/reset-password",null,body,expired?400:200);
   call("POST","auth/reset-password",null,body,400);
  }
 }

 @Test void expiredSession()throws Exception {
  String address=email();
  var session=register(address);
  var token=refreshTokens.findByUserIdAndRevokedAtIsNull(users.findByEmailNormalizedAndRole(address.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow().getId()).getFirst();
  token.setExpiresAt(LocalDateTime.now().minusSeconds(1));
  refreshTokens.save(token);
  post("auth/refresh",null,refresh(session),401);
 }

 @Test void settlementCreatesOneReimbursement()throws Exception {
  String jwt=register(email()).get("accessToken").asString(),other=register(email()).get("accessToken").asString();
  String date=LocalDate.now().toString();
  var reimbursement=new com.rupeeflow.backend.entity.Category();
  reimbursement.setName("Reimbursement");reimbursement.setType(com.rupeeflow.backend.enums.TransactionType.INCOME);
  categories.save(reimbursement);
  long category=post("categories",jwt,Map.of("name","Dinner","type","EXPENSE","active",true),201).get("id").asLong();
  var split=post("splits",jwt,Map.of("title","Dinner","totalAmount",20,"splitType","EQUAL","expenseDate",date,
    "categoryId",category,"participants",List.of(Map.of("participantName","Guest"))),201);
  String path="splits/"+split.get("id").asLong()+"/participants/"+split.get("participants").get(0).get("id").asLong()+"/settlements";
  var partial=Map.of("amount",2,"settlementDate",date);
  post(path,jwt,partial,201);post(path,jwt,partial,409);
  var body=Map.of("amount",8,"settlementDate",date);
  post(path,other,body,404);
  post(path,jwt,Map.of("amount",0,"settlementDate",date),400);
  var settlement=post(path,jwt,body,201);
  assertEquals(0,settlement.get("remaining").asInt());
  post(path,jwt,body,400);
  var income=get("transactions?type=INCOME",jwt,200).get("content");
  assertEquals(2,income.size());
  assertEquals(8,get("transactions/"+settlement.get("transactionId").asLong(),jwt,200).get("amount").asInt());
  assertEquals(10,income.get(0).get("amount").asInt()+income.get(1).get("amount").asInt());
 }

 @Test void goalDeletionReleasesAllocationsWithoutChangingTransactions()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String other=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  long incomeCategory=post("categories",jwt,categoryBody("Goal income","INCOME"),201).get("id").asLong();
  long expenseCategory=post("categories",jwt,categoryBody("Goal expense","EXPENSE"),201).get("id").asLong();
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","amount",100,
    "transactionDate",today),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",20,
    "transactionDate",today),201);
  var goal=post("savings-goals",jwt,Map.of("name","Disposable goal","targetAmount",100),201);
  String path="savings-goals/"+goal.get("id").asLong();
  post(path+"/contributions",jwt,Map.of("amount",30,"contributionDate",today),201);
  call("DELETE",path,other,null,404);
  assertEquals(1,get(path+"/contributions",jwt,200).size());
  var before=get("dashboard/summary",jwt,200);
  assertEquals(80,before.get("currentCashBalance").asInt());
  assertEquals(30,before.get("currentAllocatedSavings").asInt());
  call("DELETE",path,jwt,null,204);
  var after=get("dashboard/summary",jwt,200);
  assertEquals(80,after.get("currentCashBalance").asInt());
  assertEquals(0,after.get("currentAllocatedSavings").asInt());
  assertEquals(80,after.get("currentAvailableCash").asInt());
  assertEquals(2,get("transactions?size=100",jwt,200).get("totalElements").asInt());
  get(path+"/contributions",jwt,404);
 }

 @Test void goalStatusTracksTargetAndContributionChangesButPreservesCancellation()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  var goal=post("savings-goals",jwt,Map.of("name","Status goal","targetAmount",100),201);
  String path="savings-goals/"+goal.get("id").asLong();
  post(path+"/contributions",jwt,Map.of("amount",100,"contributionDate",today),201);
  assertEquals("COMPLETED",get(path,jwt,200).get("status").asString());
  call("PUT",path,jwt,Map.of("name","Status goal","targetAmount",150),200);
  assertEquals("ACTIVE",get(path,jwt,200).get("status").asString());
  long contribution=get(path+"/contributions",jwt,200).get(0).get("id").asLong();
  call("DELETE",path+"/contributions/"+contribution,jwt,null,204);
  assertEquals("ACTIVE",get(path,jwt,200).get("status").asString());
  post(path+"/contributions",jwt,Map.of("amount",150,"contributionDate",today),201);
  assertEquals("COMPLETED",get(path,jwt,200).get("status").asString());
  call("PUT",path,jwt,Map.of("name","Status goal","targetAmount",150,"status","CANCELLED"),200);
  long completedContribution=get(path+"/contributions",jwt,200).get(0).get("id").asLong();
  call("DELETE",path+"/contributions/"+completedContribution,jwt,null,204);
  assertEquals("CANCELLED",get(path,jwt,200).get("status").asString());
 }

 @Test void goalCompletionNotificationIsDeduplicatedAndNavigable()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  var goal=post("savings-goals",jwt,Map.of("name","Completed fixture","targetAmount",25),201);
  String path="savings-goals/"+goal.get("id").asLong();
  post(path+"/contributions",jwt,Map.of("amount",25,"contributionDate",today),201);
  var notices=get("notifications",jwt,200);
  assertEquals(1,notices.size());
  assertEquals("SAVINGS",notices.get(0).get("type").asString());
  assertEquals("/savings",notices.get(0).get("link").asString());
  call("PUT",path,jwt,Map.of("name","Completed fixture","targetAmount",25),200);
  assertEquals(1,get("notifications",jwt,200).size());
 }

 @Test void goalDateProgressAndDailySuggestionHandleBoundaries()throws Exception {
  String jwt=register(email()).get("accessToken").asString(),other=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  var future=post("savings-goals",jwt,Map.of("name","Future target","targetAmount",100,"targetDate",today.plusDays(2).toString()),201);
  String futurePath="savings-goals/"+future.get("id").asLong();
  get(futurePath,other,404);
  post(futurePath+"/contributions",jwt,Map.of("amount",25,"contributionDate",today.toString()),201);
  var futureResult=get(futurePath,jwt,200);
  assertEquals(75,futureResult.get("remaining").asInt());
  assertEquals(25,futureResult.get("progressPercent").asInt());
  assertEquals(2,futureResult.get("daysRemaining").asInt());
  assertEquals(0,futureResult.get("overdueDays").asInt());
  assertEquals(25,futureResult.get("suggestedDailyContribution").asDouble(),0.001);
  var noDate=post("savings-goals",jwt,Map.of("name","No date","targetAmount",10),201);
  assertTrue(get("savings-goals/"+noDate.get("id").asLong(),jwt,200).get("suggestedDailyContribution").isNull());
  var overdue=post("savings-goals",jwt,Map.of("name","Overdue","targetAmount",10,"targetDate",today.minusDays(3).toString()),201);
  var overdueResult=get("savings-goals/"+overdue.get("id").asLong(),jwt,200);
  assertEquals(3,overdueResult.get("overdueDays").asInt());
  assertTrue(overdueResult.get("suggestedDailyContribution").isNull());
  post("savings-goals/"+overdue.get("id").asLong()+"/contributions",jwt,Map.of("amount",20,"contributionDate",today.toString()),201);
  var exceeded=get("savings-goals/"+overdue.get("id").asLong(),jwt,200);
  assertEquals(0,exceeded.get("remaining").asInt());
  assertEquals(100,exceeded.get("progressPercent").asInt());
  assertEquals("COMPLETED",exceeded.get("status").asString());
  assertEquals(0,exceeded.get("overdueDays").asInt());
  assertTrue(exceeded.get("suggestedDailyContribution").isNull());
 }

 @Test void challengeSchedulesCatchUpAndProgressStayAccurate()throws Exception {
  String jwt=register(email()).get("accessToken").asString(),other=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata")),yesterday=today.minusDays(1);
  var increasing=post("challenges",jwt,Map.of("name","Increasing 30","challengeType","INCREASING","startDate",today.toString(),"durationDays",30,"baseAmount",1,"stepAmount",1,"targetAmount",465),201);
  assertEquals(465,increasing.get("totalPlanned").asInt());
  assertEquals(465,increasing.get("targetAmount").asInt());
  var increasingEntries=get("challenges/"+increasing.get("id").asLong()+"/entries",jwt,200);
  assertEquals(1,increasingEntries.get(0).get("plannedAmount").asInt());
  assertEquals(30,increasingEntries.get(29).get("plannedAmount").asInt());

  var reverse=post("challenges",jwt,Map.of("name","Reverse 30","challengeType","REVERSE","startDate",today.toString(),"durationDays",30,"baseAmount",30,"stepAmount",1,"targetAmount",465),201);
  assertEquals(465,reverse.get("totalPlanned").asInt());
  var reverseEntries=get("challenges/"+reverse.get("id").asLong()+"/entries",jwt,200);
  assertEquals(30,reverseEntries.get(0).get("plannedAmount").asInt());
  assertEquals(1,reverseEntries.get(29).get("plannedAmount").asInt());
  call("POST","challenges",jwt,Map.of("name","Invalid reverse","challengeType","REVERSE","startDate",today.toString(),"durationDays",3,"baseAmount",1,"stepAmount",1,"targetAmount",3),400);
  var fixed=post("challenges",jwt,Map.of("name","Fixed 30","challengeType","FIXED","startDate",today.toString(),"durationDays",30,"baseAmount",50,"stepAmount",0,"targetAmount",1500),201);
  assertEquals(1500,fixed.get("totalPlanned").asInt());

  List<Map<String,Object>> selectedDays=List.of(Map.of("dayNumber",1,"plannedAmount","100.00"),Map.of("dayNumber",3,"plannedAmount","100.00"));
  var custom=post("challenges",jwt,Map.of("name","Selected days","challengeType","CUSTOM","startDate",yesterday.toString(),"durationDays",3,"baseAmount",0,"stepAmount",0,"targetAmount","200.00","customSchedule",selectedDays),201);
  String path="challenges/"+custom.get("id").asLong();
  var schedule=get(path+"/entries",jwt,200);
  assertEquals("MISSED",schedule.get(0).get("state").asString());
  assertEquals("REST_DAY",schedule.get(1).get("state").asString());
  assertEquals("UPCOMING",schedule.get(2).get("state").asString());
  call("POST",path+"/entries",jwt,Map.of("dayNumber",2,"savingDate",today.toString(),"savedAmount",1),400);
  call("POST","challenges",jwt,Map.of("name","Duplicate days","challengeType","CUSTOM","startDate",today.toString(),"durationDays",3,"baseAmount",0,"stepAmount",0,"targetAmount",200,"customSchedule",List.of(Map.of("dayNumber",1,"plannedAmount",100),Map.of("dayNumber",1,"plannedAmount",100))),400);
  call("POST","challenges",jwt,Map.of("name","Out of range","challengeType","CUSTOM","startDate",today.toString(),"durationDays",3,"baseAmount",0,"stepAmount",0,"targetAmount",100,"customSchedule",List.of(Map.of("dayNumber",4,"plannedAmount",100))),400);
  call("POST","challenges",jwt,Map.of("name","Mismatched custom","challengeType","CUSTOM","startDate",today.toString(),"durationDays",3,"baseAmount",0,"stepAmount",0,"targetAmount",200,"customSchedule",List.of(Map.of("dayNumber",1,"plannedAmount",100))),400);
  call("POST","challenges",jwt,Map.of("name","Negative custom amount","challengeType","CUSTOM","startDate",today.toString(),"durationDays",3,"baseAmount",0,"stepAmount",0,"targetAmount",100,"customSchedule",List.of(Map.of("dayNumber",1,"plannedAmount",-1))),400);
  assertEquals(404,get(path,other,404).get("status").asInt());

  post(path+"/entries",jwt,Map.of("dayNumber",1,"savingDate",today.toString(),"savedAmount",50),200);
  var partial=get(path+"/entries",jwt,200);
  assertEquals("PARTIALLY_SAVED",partial.get(0).get("state").asString());
  assertEquals("REST_DAY",partial.get(1).get("state").asString());
  assertEquals(50,get(path,jwt,200).get("suggestedCatchUpAmount").asDouble(),0.001);
  assertEquals(0,get(path,jwt,200).get("missedDays").asInt());
  call("PATCH",path+"/status",jwt,Map.of("status","COMPLETED"),400);
  post(path+"/entries",jwt,Map.of("dayNumber",3,"savingDate",today.toString(),"savedAmount",175),200);
  assertEquals("COMPLETED",get(path,jwt,200).get("status").asString());
  assertEquals(225,get(path,jwt,200).get("saved").asInt());
  assertEquals(100,get(path,jwt,200).get("progressPercent").asInt());
  assertEquals(0,get(path,jwt,200).get("remaining").asInt());
  assertEquals(0,get(path,jwt,200).get("remainingDays").asInt());
  call("PATCH",path+"/status",jwt,Map.of("status","PAUSED"),400);
  call("PATCH",path+"/status",jwt,Map.of("status","CANCELLED"),400);
  assertEquals(0,get("dashboard/summary",jwt,200).get("currentCashBalance").asInt());
  assertEquals(0,get("dashboard/summary",jwt,200).get("currentAllocatedSavings").asInt());
  assertEquals(0,get("dashboard/summary",jwt,200).get("currentAvailableCash").asInt());
  assertEquals(0,get("transactions?size=100",jwt,200).get("totalElements").asInt());

  var paused=post("challenges",jwt,Map.of("name","Paused schedule","challengeType","FIXED","startDate",yesterday.toString(),"durationDays",3,"baseAmount",10,"stepAmount",0,"targetAmount",30),201);
  String pausedPath="challenges/"+paused.get("id").asLong();
  call("PATCH",pausedPath+"/status",jwt,Map.of("status","PAUSED"),200);
  assertEquals("INACTIVE",get(pausedPath+"/entries",jwt,200).get(0).get("state").asString());
  call("PATCH",pausedPath+"/status",jwt,Map.of("status","ACTIVE"),200);
  assertEquals("MISSED",get(pausedPath+"/entries",jwt,200).get(0).get("state").asString());
  var cancelled=post("challenges",jwt,Map.of("name","Cancelled schedule","challengeType","FIXED","startDate",yesterday.toString(),"durationDays",1,"baseAmount",10,"stepAmount",0,"targetAmount",10),201);
  String cancelledPath="challenges/"+cancelled.get("id").asLong();
  call("PATCH",cancelledPath+"/status",jwt,Map.of("status","CANCELLED"),200);
  assertEquals("INACTIVE",get(cancelledPath+"/entries",jwt,200).get(0).get("state").asString());
  call("PATCH",cancelledPath+"/status",jwt,Map.of("status","ACTIVE"),400);
 }

 @Test void splitDeletionPreservesExpenseAndRejectsSettlementHistory()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String other=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  long category=post("categories",jwt,categoryBody("Split deletion","EXPENSE"),201).get("id").asLong();
  var reimbursement=new com.rupeeflow.backend.entity.Category();
  reimbursement.setName("Reimbursement");reimbursement.setType(com.rupeeflow.backend.enums.TransactionType.INCOME);
  categories.save(reimbursement);
  var removable=post("splits",jwt,Map.of("title","No settlement","totalAmount",20,"splitType","EQUAL",
    "expenseDate",today,"categoryId",category,"participants",List.of(Map.of("participantName","Guest"))),201);
  var retained=post("splits",jwt,Map.of("title","Settled split","totalAmount",10,"ownerShare",0,
    "splitType","CUSTOM","expenseDate",today,"categoryId",category,
    "participants",List.of(Map.of("participantName","Guest","shareAmount",10))),201);
  String retainedPath="splits/"+retained.get("id").asLong();
  call("DELETE","splits/"+removable.get("id").asLong(),other,null,404);
  call("DELETE","splits/"+removable.get("id").asLong(),jwt,null,204);
  assertEquals(2,get("transactions?type=EXPENSE&size=100",jwt,200).get("totalElements").asInt());
  var participant=retained.get("participants").get(0);
  post(retainedPath+"/participants/"+participant.get("id").asLong()+"/settlements",jwt,
    Map.of("amount",3,"settlementDate",today),201);
  var conflict=call("DELETE",retainedPath,jwt,null,409);
  assertEquals("A split with settlement history cannot be deleted",
    json.readTree(conflict.body()).get("message").asString());
  get(retainedPath,jwt,200);
  assertEquals(1,get("transactions?type=INCOME&size=100",jwt,200).get("totalElements").asInt());
  assertEquals(2,get("transactions?type=EXPENSE&size=100",jwt,200).get("totalElements").asInt());
 }

 @Test void concurrentSettlementsCannotOverpayOrCreateFailedIncome()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  long category=post("categories",jwt,categoryBody("Concurrent split","EXPENSE"),201).get("id").asLong();
  var reimbursement=new com.rupeeflow.backend.entity.Category();
  reimbursement.setName("Reimbursement");reimbursement.setType(com.rupeeflow.backend.enums.TransactionType.INCOME);
  categories.save(reimbursement);
  var split=post("splits",jwt,Map.of("title","Concurrent","totalAmount",10,"ownerShare",0,
    "splitType","CUSTOM","expenseDate",today,"categoryId",category,
    "participants",List.of(Map.of("participantName","Guest","shareAmount",10))),201);
  long participantId=split.get("participants").get(0).get("id").asLong();
  String path="http://localhost:"+port+"/api/splits/"+split.get("id").asLong()
    +"/participants/"+participantId+"/settlements";
  var request=HttpRequest.newBuilder(URI.create(path)).header("Authorization","Bearer "+jwt)
    .header("Content-Type","application/json")
    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(Map.of("amount",7,"settlementDate",today))))
    .build();
  var first=client.sendAsync(request,HttpResponse.BodyHandlers.ofByteArray());
  var second=client.sendAsync(request,HttpResponse.BodyHandlers.ofByteArray());
  List<Integer> statuses=List.of(first.get().statusCode(),second.get().statusCode());
  assertEquals(1,statuses.stream().filter(status->status==201).count(),statuses.toString());
  assertEquals(1,statuses.stream().filter(status->status==400).count(),statuses.toString());
  var result=get("splits/"+split.get("id").asLong(),jwt,200);
  assertEquals(7,result.get("participants").get(0).get("paid").asInt());
  assertEquals(3,result.get("participants").get(0).get("pending").asInt());
  assertEquals(1,get("transactions?type=INCOME&size=100",jwt,200).get("totalElements").asInt());
 }

 @Test void dashboardAnalyticsAndAllowanceSeparatePeriodAndCurrentBalances()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  LocalDate previous=today.withDayOfMonth(1).minusDays(1);
  LocalDate future=today.plusDays(1);
  long incomeCategory=post("categories",jwt,categoryBody("Balance income","INCOME"),201).get("id").asLong();
  long expenseCategory=post("categories",jwt,categoryBody("Balance expense","EXPENSE"),201).get("id").asLong();
  post("income-sources",jwt,Map.of("sourceName","Expected only","expectedAmount",10000,
    "frequency","MONTHLY","primary",true,"active",true),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","amount",1000,
    "transactionDate",previous.toString()),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",100,
    "transactionDate",previous.toString()),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","amount",200,
    "transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",50,
    "transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","amount",1000,
    "transactionDate",future.toString()),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",500,
    "transactionDate",future.toString()),201);
  var goal=post("savings-goals",jwt,Map.of("name","Period allocations","targetAmount",1000),201);
  String contributionPath="savings-goals/"+goal.get("id").asLong()+"/contributions";
  post(contributionPath,jwt,Map.of("amount",100,"contributionDate",previous.toString()),201);
  post(contributionPath,jwt,Map.of("amount",20,"contributionDate",today.toString()),201);
  post(contributionPath,jwt,Map.of("amount",100,"contributionDate",future.toString()),201);
  var challenge=post("challenges",jwt,Map.of("name","Separate challenge","challengeType","FIXED",
    "startDate",today.toString(),"durationDays",1,"baseAmount",10,"stepAmount",0,"targetAmount",10),201);
  post("challenges/"+challenge.get("id").asLong()+"/entries",jwt,
    Map.of("dayNumber",1,"savingDate",today.toString(),"savedAmount",10),200);

  var dashboard=get("dashboard/summary",jwt,200);
  assertEquals(200,dashboard.get("periodIncome").asInt());
  assertEquals(50,dashboard.get("periodExpenses").asInt());
  assertEquals(150,dashboard.get("periodNetCashFlow").asInt());
  assertEquals(20,dashboard.get("periodSavingsContributions").asInt());
  assertEquals(1050,dashboard.get("currentCashBalance").asInt());
  assertEquals(120,dashboard.get("currentAllocatedSavings").asInt());
  assertEquals(930,dashboard.get("currentAvailableCash").asInt());

  var selected=get("dashboard/summary?from="+previous+"&to="+future,jwt,200);
  assertEquals(2200,selected.get("periodIncome").asInt());
  assertEquals(650,selected.get("periodExpenses").asInt());
  assertEquals(1550,selected.get("periodNetCashFlow").asInt());
  assertEquals(220,selected.get("periodSavingsContributions").asInt());
  assertEquals(1050,selected.get("currentCashBalance").asInt());
  assertEquals(120,selected.get("currentAllocatedSavings").asInt());
  get("dashboard/summary?from="+future.plusDays(1)+"&to="+future,jwt,400);

  var analytics=get("analytics/overview",jwt,200);
  assertEquals(1200,analytics.get("periodIncome").asInt());
  assertEquals(150,analytics.get("periodExpenses").asInt());
  assertEquals(1050,analytics.get("periodNetCashFlow").asInt());
  assertEquals(120,analytics.get("periodSavingsContributions").asInt());
  assertEquals(1050,analytics.get("currentCashBalance").asInt());
  assertEquals(120,analytics.get("currentAllocatedSavings").asInt());
  assertEquals(930,analytics.get("currentAvailableCash").asInt());
  JsonNode currentMonth=null;
  for(JsonNode row:get("analytics/monthly",jwt,200))
   if(row.get("month").asString().equals(today.toString().substring(0,7)))currentMonth=row;
  assertNotNull(currentMonth);
  assertEquals(200,currentMonth.get("income").asInt());
  assertEquals(50,currentMonth.get("expenses").asInt());
  assertEquals(150,get("analytics/categories",jwt,200).get(0).get("amount").asInt());

  post("budgets",jwt,Map.of("name","Overall allowance","limitAmount",500,
    "startDate",today.withDayOfMonth(1).toString(),"endDate",today.withDayOfMonth(today.lengthOfMonth()).toString(),
    "warningPercentage",80),201);
  post("budgets",jwt,Map.of("name","Category allowance","categoryId",expenseCategory,"limitAmount",300,
    "startDate",today.withDayOfMonth(1).toString(),"endDate",today.withDayOfMonth(today.lengthOfMonth()).toString(),
    "warningPercentage",80),201);
  var allowance=get("allowance",jwt,200);
  assertEquals(450,allowance.get("remainingBudget").asInt());
  assertEquals(1050,allowance.get("currentCashBalance").asInt());
  assertEquals(120,allowance.get("currentAllocatedSavings").asInt());
  assertEquals(930,allowance.get("currentAvailableCash").asInt());
  assertEquals(120,allowance.get("periodSavingsContributions").asInt());
  int remainingDays=allowance.get("remainingDays").asInt();
  // JsonNode.asString() normalizes a numeric node's insignificant trailing zero
  // (30.00 becomes 30.0). Compare the exact financial value without making
  // BigDecimal scale part of the wire-format assertion.
  assertEquals(0,new java.math.BigDecimal("450.00").divide(java.math.BigDecimal.valueOf(remainingDays),2,
    java.math.RoundingMode.HALF_UP).compareTo(new java.math.BigDecimal(allowance.get("allowance").asString())));

  String zeroIncome=register(email()).get("accessToken").asString();
  long zeroExpenseCategory=post("categories",zeroIncome,categoryBody("Zero income expense","EXPENSE"),201).get("id").asLong();
  long zeroIncomeCategory=post("categories",zeroIncome,categoryBody("Zero income actual","INCOME"),201).get("id").asLong();
  post("income-sources",zeroIncome,Map.of("sourceName","Expected but not received","expectedAmount",5000,
    "frequency","MONTHLY","primary",true,"active",true),201);
  post("transactions",zeroIncome,Map.of("categoryId",zeroExpenseCategory,"type","EXPENSE","amount",30,
    "transactionDate",today.toString()),201);
  post("transactions",zeroIncome,Map.of("categoryId",zeroIncomeCategory,"type","INCOME","amount",999,
    "transactionDate",future.toString()),201);
  var zeroGoal=post("savings-goals",zeroIncome,Map.of("name","Overallocated","targetAmount",100),201);
  post("savings-goals/"+zeroGoal.get("id").asLong()+"/contributions",zeroIncome,
    Map.of("amount",40,"contributionDate",today.toString()),201);
  post("savings-goals/"+zeroGoal.get("id").asLong()+"/contributions",zeroIncome,
    Map.of("amount",500,"contributionDate",future.toString()),201);
  var negative=get("dashboard/summary",zeroIncome,200);
  assertEquals(0,negative.get("periodIncome").asInt());
  assertEquals(30,negative.get("periodExpenses").asInt());
  assertEquals(-30,negative.get("currentCashBalance").asInt());
  assertEquals(40,negative.get("currentAllocatedSavings").asInt());
  assertEquals(-70,negative.get("currentAvailableCash").asInt());
  var zeroAllowance=get("allowance",zeroIncome,200);
  assertEquals(-70,zeroAllowance.get("currentAvailableCash").asInt());
  assertEquals(0,zeroAllowance.get("allowance").asInt());
 }

 @Test void groupedDashboardAndFinancialListAggregatesPreserveValues()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  var borrowed=post("money-obligations",jwt,Map.of("kind","BORROWED","personName","Borrowed test","amount",100,"eventDate",today.toString(),"dueDate",today.plusDays(5).toString()),201);
  post("money-obligations",jwt,Map.of("kind","LENT","personName","Lent test","amount",40,"eventDate",today.toString(),"dueDate",today.plusDays(5).toString()),201);
  var summary=get("dashboard/summary",jwt,200);
  assertEquals(60,summary.get("currentAvailableCash").asInt());
  assertEquals(0,summary.get("periodIncome").asInt());
  assertEquals(0,summary.get("periodExpenses").asInt());
  call("POST","money-obligations/"+borrowed.get("id").asLong()+"/settle",jwt,null,200);
  assertEquals(-40,get("dashboard/summary",jwt,200).get("currentAvailableCash").asInt());

  var first=post("savings-goals",jwt,Map.of("name","Grouped one","targetAmount",100),201);
  var second=post("savings-goals",jwt,Map.of("name","Grouped two","targetAmount",100),201);
  post("savings-goals/"+first.get("id").asLong()+"/contributions",jwt,Map.of("amount",25,"contributionDate",today.toString()),201);
  post("savings-goals/"+first.get("id").asLong()+"/contributions",jwt,Map.of("amount",5,"contributionDate",today.toString()),201);
  post("savings-goals/"+second.get("id").asLong()+"/contributions",jwt,Map.of("amount",10,"contributionDate",today.toString()),201);
  Map<String,Integer> totals=new HashMap<>();for(JsonNode goal:get("savings-goals",jwt,200))totals.put(goal.get("name").asString(),goal.get("contributed").asInt());
  assertEquals(30,totals.get("Grouped one"));assertEquals(10,totals.get("Grouped two"));
 }

 @Test void groupedSplitListAggregatesPreserveSettlementValuesAndOwnership()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String other=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  long category=post("categories",jwt,categoryBody("Grouped split expense","EXPENSE"),201).get("id").asLong();
  var first=post("splits",jwt,Map.of("title","Grouped split one","totalAmount",20,"ownerShare",0,"splitType","CUSTOM","expenseDate",today,"categoryId",category,"participants",List.of(Map.of("participantName","Alice","shareAmount",10),Map.of("participantName","Bob","shareAmount",10))),201);
  post("splits",jwt,Map.of("title","Grouped split two","totalAmount",12,"ownerShare",0,"splitType","CUSTOM","expenseDate",today,"categoryId",category,"participants",List.of(Map.of("participantName","Cara","shareAmount",6),Map.of("participantName","Dan","shareAmount",6))),201);
  post("splits/"+first.get("id").asLong()+"/participants/"+first.get("participants").get(0).get("id").asLong()+"/settlements",jwt,Map.of("amount",4,"settlementDate",today),201);
  assertEquals(0,get("splits",other,200).size());
  Map<String,JsonNode> byTitle=new HashMap<>();for(JsonNode split:get("splits",jwt,200))byTitle.put(split.get("title").asString(),split);
  JsonNode alice=byTitle.get("Grouped split one").get("participants").get(0);
  assertEquals(4,alice.get("paid").asInt());assertEquals(6,alice.get("pending").asInt());
  JsonNode bob=byTitle.get("Grouped split one").get("participants").get(1);
  assertEquals(0,bob.get("paid").asInt());assertEquals(10,bob.get("pending").asInt());
  assertEquals(0,byTitle.get("Grouped split two").get("participants").get(0).get("paid").asInt());
 }

 Map<String,Object> categoryBody(String name,String type){
  return Map.of("name",name,"type",type,"active",true);
 }

 @Test void incomeComparisonProratesFrequenciesAndScopesActualIncome()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String other=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  LocalDate from=today.withDayOfMonth(1);
  long incomeCategory=post("categories",jwt,categoryBody("Comparison income","INCOME"),201).get("id").asLong();
  long otherIncomeCategory=post("categories",other,categoryBody("Other income","INCOME"),201).get("id").asLong();
  var daily=post("income-sources",jwt,Map.of("sourceName","Daily","expectedAmount",10,
    "frequency","DAILY","primary",true,"active",true),201);
  var weekly=post("income-sources",jwt,Map.of("sourceName","Weekly","expectedAmount",70,
    "frequency","WEEKLY","primary",false,"active",true),201);
  var monthly=post("income-sources",jwt,Map.of("sourceName","Monthly","expectedAmount",300,
    "frequency","MONTHLY","primary",false,"active",true),201);
  var irregular=post("income-sources",jwt,Map.of("sourceName","Irregular","expectedAmount",600,
    "frequency","IRREGULAR","primary",false,"active",true),201);
  var missing=post("income-sources",jwt,Map.of("sourceName","Unplanned","frequency","MONTHLY",
    "primary",false,"active",true),201);
  var inactive=post("income-sources",jwt,Map.of("sourceName","Inactive","expectedAmount",400,
    "frequency","MONTHLY","primary",false,"active",false),201);
  java.util.function.BiConsumer<Long,Map<String,Object>> addIncome=(source,fields)->{
   try {
    var transaction=new HashMap<String,Object>(Map.of("categoryId",incomeCategory,"type","INCOME",
      "amount",fields.get("amount"),"transactionDate",fields.get("date")));
    if(source!=null)transaction.put("incomeSourceId",source);
    post("transactions",jwt,transaction,201);
   } catch(Exception exception){throw new RuntimeException(exception);}
  };
  addIncome.accept(daily.get("id").asLong(),Map.of("amount",30,"date",from.toString()));
  addIncome.accept(daily.get("id").asLong(),Map.of("amount",99,"date",from.minusDays(1).toString()));
  addIncome.accept(daily.get("id").asLong(),Map.of("amount",99,"date",today.plusDays(1).toString()));
  addIncome.accept(weekly.get("id").asLong(),Map.of("amount",40,"date",today.toString()));
  addIncome.accept(monthly.get("id").asLong(),Map.of("amount",110,"date",today.toString()));
  addIncome.accept(irregular.get("id").asLong(),Map.of("amount",50,"date",today.toString()));
  addIncome.accept(missing.get("id").asLong(),Map.of("amount",20,"date",today.toString()));
  addIncome.accept(inactive.get("id").asLong(),Map.of("amount",5,"date",today.toString()));
  addIncome.accept(null,Map.of("amount",7,"date",today.toString()));
  post("transactions",other,Map.of("categoryId",otherIncomeCategory,"type","INCOME","amount",999,
    "transactionDate",today.toString()),201);

  JsonNode comparison=get("income-sources/comparison?from="+from+"&to="+today,jwt,200);
  assertEquals(262,comparison.get("actualIncome").asInt());
  assertEquals(7,comparison.get("unassignedActualIncome").asInt());
  JsonNode dailyRow=null,weeklyRow=null,monthlyRow=null,irregularRow=null,missingRow=null,inactiveRow=null;
  for(JsonNode row:comparison.get("sources")){
   switch(row.get("sourceName").asString()){
    case "Daily" -> dailyRow=row;
    case "Weekly" -> weeklyRow=row;
    case "Monthly" -> monthlyRow=row;
    case "Irregular" -> irregularRow=row;
    case "Unplanned" -> missingRow=row;
    case "Inactive" -> inactiveRow=row;
   }
  }
  assertNotNull(dailyRow);assertEquals("AVAILABLE",dailyRow.get("expectedStatus").asString());
  assertEquals(10*today.getDayOfMonth(),dailyRow.get("expectedIncome").asInt());
  assertEquals(-10*today.getDayOfMonth()+30,dailyRow.get("difference").asInt());
  assertEquals(30,dailyRow.get("actualIncome").asInt());
  assertEquals(40,weeklyRow.get("actualIncome").asInt());
  assertEquals(0,new java.math.BigDecimal("70").multiply(java.math.BigDecimal.valueOf(today.getDayOfMonth()))
    .divide(java.math.BigDecimal.valueOf(7),2,java.math.RoundingMode.HALF_UP)
    .compareTo(new java.math.BigDecimal(weeklyRow.get("expectedIncome").asString())));
  assertEquals(0,new java.math.BigDecimal("300").multiply(java.math.BigDecimal.valueOf(today.getDayOfMonth()))
    .divide(java.math.BigDecimal.valueOf(today.lengthOfMonth()),2,java.math.RoundingMode.HALF_UP)
    .compareTo(new java.math.BigDecimal(monthlyRow.get("expectedIncome").asString())));
  assertEquals("IRREGULAR",irregularRow.get("expectedStatus").asString());
  assertTrue(irregularRow.get("expectedIncome").isNull());
  assertEquals("NOT_CONFIGURED",missingRow.get("expectedStatus").asString());
  assertTrue(missingRow.get("difference").isNull());
  assertEquals("INACTIVE",inactiveRow.get("expectedStatus").asString());
  assertEquals(5,inactiveRow.get("actualIncome").asInt());
  assertEquals(400,inactiveRow.get("expectedAmountPerFrequency").asInt());
  LocalDate priorMonthStart=from.minusMonths(1);
  var multiMonth=get("income-sources/comparison?from="+priorMonthStart+"&to="+today,jwt,200);
  JsonNode multiMonthSource=null;
  for(JsonNode row:multiMonth.get("sources"))
   if(row.get("sourceName").asString().equals("Monthly"))multiMonthSource=row;
  assertNotNull(multiMonthSource);
  var monthlyExpected=new java.math.BigDecimal("300").add(new java.math.BigDecimal("300")
    .multiply(java.math.BigDecimal.valueOf(today.getDayOfMonth()))
    .divide(java.math.BigDecimal.valueOf(today.lengthOfMonth()),2,java.math.RoundingMode.HALF_UP));
  assertEquals(0,monthlyExpected.compareTo(new java.math.BigDecimal(multiMonthSource.get("expectedIncome").asString())));
  var summary=get("dashboard/summary?from="+from+"&to="+today,jwt,200);
  assertEquals(262,summary.get("periodIncome").asInt());
  assertEquals(361,summary.get("currentCashBalance").asInt());
  get("income-sources/comparison?from="+from+"&to="+today.plusDays(1),jwt,400);
  get("income-sources/comparison?from="+today+"&to="+from,jwt,400);
  get("income-sources/comparison?from="+from,jwt,400);
 }

 @Test void personalizedInsightsReflectOccupationAndRecordedConditions()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  for(String occupation:List.of("STUDENT","PROFESSIONAL","BUSINESS_OWNER","FREELANCER","OTHER")){
   call("PUT","profile",jwt,Map.of("occupation",occupation,"currency","INR","onboardingCompleted",true),200);
   JsonNode insights=get("analytics/insights/personalized",jwt,200);
   assertEquals(1,insights.size());
   assertEquals("INSUFFICIENT_DATA",insights.get(0).get("id").asString());
   assertTrue(insights.get(0).get("message").asString().toLowerCase(Locale.ROOT)
     .contains(switch(occupation){case "STUDENT"->"student";case "PROFESSIONAL"->"professional";
      case "BUSINESS_OWNER"->"business";case "FREELANCER"->"freelance";default->"actual";}));
  }

  call("PUT","profile",jwt,Map.of("occupation","FREELANCER","currency","INR","onboardingCompleted",true),200);
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  long incomeCategory=post("categories",jwt,categoryBody("Expected income","INCOME"),201).get("id").asLong();
  long expenseCategory=post("categories",jwt,categoryBody("Travel","EXPENSE"),201).get("id").asLong();
  var source=post("income-sources",jwt,Map.of("sourceName","Client work","expectedAmount",1000,
    "frequency","MONTHLY","primary",true,"active",true),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","incomeSourceId",source.get("id").asLong(),
    "amount",100,"transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",200,
    "transactionDate",today.toString()),201);
  post("budgets",jwt,Map.of("name","Travel limit","categoryId",expenseCategory,"limitAmount",100,
    "startDate",today.withDayOfMonth(1).toString(),"endDate",today.withDayOfMonth(today.lengthOfMonth()).toString(),
    "warningPercentage",80),201);
  post("bills",jwt,Map.of("name","Upcoming fixture","categoryId",expenseCategory,"amount",50,
    "frequency","MONTHLY","nextDueDate",today.plusDays(3).toString(),"active",true),201);
  JsonNode insights=get("analytics/insights/personalized",jwt,200);
  Set<String> ids=new HashSet<>();
  for(JsonNode insight:insights){
   ids.add(insight.get("id").asString());
   assertFalse(insight.get("message").asString().contains("₹0.00")&&insight.get("id").asString().startsWith("INCOME_BELOW"));
   assertTrue(insight.get("href").asString().startsWith("/"));
  }
  assertTrue(ids.contains("NEGATIVE_AVAILABLE_CASH"));
  assertTrue(ids.contains("BUDGET_OVERSPENT_"+get("budgets",jwt,200).get(0).get("id").asLong()));
  assertTrue(ids.contains("INCOME_BELOW_EXPECTED_"+source.get("id").asLong()));
  assertTrue(ids.contains("BILLS_DUE_SOON"));
  assertTrue(ids.size()<=5);

  String other=register(email()).get("accessToken").asString();
  JsonNode otherInsights=get("analytics/insights/personalized",other,200);
  assertFalse(otherInsights.toString().contains("Client work"));
  assertFalse(otherInsights.toString().contains("Upcoming fixture"));
 }

 @Test void budgetPeriodUtilizationAndAllowanceUseNonOverlappingCashRules()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  LocalDate monthStart=today.withDayOfMonth(1),monthEnd=today.withDayOfMonth(today.lengthOfMonth());
  LocalDate previousMonth=today.minusMonths(1);
  LocalDate previousStart=previousMonth.withDayOfMonth(1),previousEnd=previousMonth.withDayOfMonth(previousMonth.lengthOfMonth());
  LocalDate nextMonth=monthEnd.plusDays(1);
  long incomeCategory=post("categories",jwt,categoryBody("Allowance income","INCOME"),201).get("id").asLong();
  long expenseCategory=post("categories",jwt,categoryBody("Allowance expense","EXPENSE"),201).get("id").asLong();
  post("income-sources",jwt,Map.of("sourceName","Unreceived plan","expectedAmount",50000,
    "frequency","MONTHLY","primary",true,"active",true),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","amount",1000,"transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",80,"transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",500,"transactionDate",today.plusDays(1).toString()),201);
  post("transactions",jwt,Map.of("categoryId",expenseCategory,"type","EXPENSE","amount",40,"transactionDate",previousEnd.toString()),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","amount",9999,"transactionDate",today.plusDays(1).toString()),201);
  var goal=post("savings-goals",jwt,Map.of("name","Historical allocation","targetAmount",500),201);
  post("savings-goals/"+goal.get("id").asLong()+"/contributions",jwt,
    Map.of("amount",30,"contributionDate",previousEnd.toString()),201);
  post("savings-goals/"+goal.get("id").asLong()+"/contributions",jwt,
    Map.of("amount",10000,"contributionDate",today.plusDays(1).toString()),201);
  post("budgets",jwt,Map.of("name","Overall current","limitAmount",1000,"startDate",monthStart.toString(),
    "endDate",monthEnd.toString(),"warningPercentage",80),201);
  post("budgets",jwt,Map.of("name","Category current","categoryId",expenseCategory,"limitAmount",100,
    "startDate",monthStart.toString(),"endDate",monthEnd.toString(),"warningPercentage",80),201);
  post("budgets",jwt,Map.of("name","Category expired","categoryId",expenseCategory,"limitAmount",50,
    "startDate",previousStart.toString(),"endDate",previousEnd.toString(),"warningPercentage",80),201);
  post("budgets",jwt,Map.of("name","Category upcoming","categoryId",expenseCategory,"limitAmount",100,
    "startDate",nextMonth.toString(),"endDate",nextMonth.plusDays(4).toString(),"warningPercentage",80),201);
  JsonNode budgetsResponse=get("budgets",jwt,200);
  Map<String,JsonNode> byName=new HashMap<>();
  for(JsonNode budget:budgetsResponse)byName.put(budget.get("name").asString(),budget);
  assertEquals(80,byName.get("Overall current").get("spent").asInt());
  assertEquals(80,byName.get("Category current").get("spent").asInt());
  assertEquals(20,byName.get("Category current").get("remaining").asInt());
  assertEquals(80,byName.get("Category current").get("usagePercent").asInt());
  assertEquals(40,byName.get("Category expired").get("spent").asInt());
  assertEquals(0,byName.get("Category upcoming").get("spent").asInt());
  var allowance=get("allowance",jwt,200);
  assertEquals(880,allowance.get("currentCashBalance").asInt());
  assertEquals(30,allowance.get("currentAllocatedSavings").asInt());
  assertEquals(850,allowance.get("currentAvailableCash").asInt());
  assertEquals(920,allowance.get("remainingBudget").asInt());
  assertEquals("AVAILABLE_CASH",allowance.get("limitingConstraint").asString());
  assertEquals(0,new java.math.BigDecimal("850.00").divide(java.math.BigDecimal.valueOf(allowance.get("remainingDays").asInt()),
    2,java.math.RoundingMode.HALF_UP).compareTo(new java.math.BigDecimal(allowance.get("allowance").asString())));
  var lastDay=get("allowance?from="+today+"&to="+today,jwt,200);
  assertEquals(1,lastDay.get("remainingDays").asInt());
  assertEquals(850,lastDay.get("allowance").asInt());
  var summary=get("dashboard/summary?from="+monthStart+"&to="+today,jwt,200);
  assertEquals(1000,summary.get("periodIncome").asInt());
  assertEquals(80,summary.get("periodExpenses").asInt());
  assertEquals(920,summary.get("periodNetCashFlow").asInt());
  assertEquals(0,summary.get("periodSavingsContributions").asInt());
  assertEquals(850,summary.get("currentAvailableCash").asInt());
  var analytics=get("analytics/overview",jwt,200);
  assertEquals(880,analytics.get("periodNetCashFlow").asInt());
  var analyticsPeriod=get("dashboard/summary?from="+today.minusMonths(11).withDayOfMonth(1)+"&to="+today,jwt,200);
  assertEquals(analytics.get("periodIncome").asInt(),analyticsPeriod.get("periodIncome").asInt());
  assertEquals(analytics.get("periodExpenses").asInt(),analyticsPeriod.get("periodExpenses").asInt());
  assertEquals(analytics.get("periodNetCashFlow").asInt(),analyticsPeriod.get("periodNetCashFlow").asInt());
  assertEquals(analytics.get("currentAvailableCash").asInt(),analyticsPeriod.get("currentAvailableCash").asInt());

  String noBudget=register(email()).get("accessToken").asString();
  long noBudgetIncome=post("categories",noBudget,categoryBody("Income no budget","INCOME"),201).get("id").asLong();
  post("transactions",noBudget,Map.of("categoryId",noBudgetIncome,"type","INCOME","amount",500,"transactionDate",today.toString()),201);
  var noBudgetAllowance=get("allowance",noBudget,200);
  assertEquals(0,noBudgetAllowance.get("allowance").asInt());
  assertEquals("NO_ACTIVE_BUDGET",noBudgetAllowance.get("limitingConstraint").asString());

  String exhausted=register(email()).get("accessToken").asString();
  long exhaustedIncome=post("categories",exhausted,categoryBody("Income exhausted","INCOME"),201).get("id").asLong();
  long exhaustedExpense=post("categories",exhausted,categoryBody("Expense exhausted","EXPENSE"),201).get("id").asLong();
  post("transactions",exhausted,Map.of("categoryId",exhaustedIncome,"type","INCOME","amount",500,"transactionDate",today.toString()),201);
  post("transactions",exhausted,Map.of("categoryId",exhaustedExpense,"type","EXPENSE","amount",100,"transactionDate",today.toString()),201);
  post("budgets",exhausted,Map.of("name","Exhausted today","limitAmount",100,"startDate",monthStart.toString(),
    "endDate",monthEnd.toString(),"warningPercentage",80),201);
  var exhaustedAllowance=get("allowance",exhausted,200);
  assertEquals(0,exhaustedAllowance.get("allowance").asInt());
  assertEquals("REMAINING_BUDGET",exhaustedAllowance.get("limitingConstraint").asString());

  String negative=register(email()).get("accessToken").asString();
  long negativeExpense=post("categories",negative,categoryBody("Negative expense","EXPENSE"),201).get("id").asLong();
  post("transactions",negative,Map.of("categoryId",negativeExpense,"type","EXPENSE","amount",50,"transactionDate",today.toString()),201);
  post("budgets",negative,Map.of("name","Negative cash budget","limitAmount",500,"startDate",monthStart.toString(),
    "endDate",monthEnd.toString(),"warningPercentage",80),201);
  var negativeAllowance=get("allowance",negative,200);
  assertEquals(-50,negativeAllowance.get("currentAvailableCash").asInt());
  assertEquals(0,negativeAllowance.get("allowance").asInt());
  assertEquals("AVAILABLE_CASH",negativeAllowance.get("limitingConstraint").asString());

  String zero=register(email()).get("accessToken").asString();
  long zeroIncome=post("categories",zero,categoryBody("Zero income","INCOME"),201).get("id").asLong();
  long zeroExpense=post("categories",zero,categoryBody("Zero expense","EXPENSE"),201).get("id").asLong();
  post("transactions",zero,Map.of("categoryId",zeroIncome,"type","INCOME","amount",100,"transactionDate",today.toString()),201);
  post("transactions",zero,Map.of("categoryId",zeroExpense,"type","EXPENSE","amount",100,"transactionDate",today.toString()),201);
  post("budgets",zero,Map.of("name","Zero available budget","limitAmount",500,"startDate",monthStart.toString(),
    "endDate",monthEnd.toString(),"warningPercentage",80),201);
  var zeroAllowance=get("allowance",zero,200);
  assertEquals(0,zeroAllowance.get("currentAvailableCash").asInt());
  assertEquals(0,zeroAllowance.get("allowance").asInt());
  assertEquals("AVAILABLE_CASH",zeroAllowance.get("limitingConstraint").asString());
 }

 @Test void duplicateRenameReturnsConflictAndPreservesName()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  var target=post("categories",jwt,categoryBody("Lunch","EXPENSE"),201);
  post("categories",jwt,categoryBody("Dinner","EXPENSE"),201);
  String path="categories/"+target.get("id").asLong();
  var conflict=json.readTree(call("PUT",path,jwt,categoryBody(" dinner ","EXPENSE"),409).body());
  assertEquals("Category already exists",conflict.get("message").asString());
  var systemCategory=new com.rupeeflow.backend.entity.Category();
  systemCategory.setName("Default expense");
  systemCategory.setType(com.rupeeflow.backend.enums.TransactionType.EXPENSE);
  categories.save(systemCategory);
  call("PUT",path,jwt,categoryBody("Default expense","EXPENSE"),409);
  assertEquals("Lunch",categories.findById(target.get("id").asLong()).orElseThrow().getName());
 }

 @Test void unchangedCategoryNameAllowsOtherEdits()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  var body=new HashMap<>(categoryBody("Travel","EXPENSE"));
  var category=post("categories",jwt,body,201);
  body.put("color","#123456");
  call("PUT","categories/"+category.get("id").asLong(),jwt,body,200);
  assertEquals("#123456",categories.findById(category.get("id").asLong()).orElseThrow().getColor());
 }

 @Test void validRenameRespectsUserAndRequestedType()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String other=register(email()).get("accessToken").asString();
  var target=post("categories",jwt,categoryBody("Old","EXPENSE"),201);
  post("categories",jwt,categoryBody("New","INCOME"),201);
  post("categories",other,categoryBody("New","EXPENSE"),201);
  String path="categories/"+target.get("id").asLong();
  call("PUT",path,jwt,categoryBody("New","EXPENSE"),200);
  call("PUT",path,jwt,categoryBody("New","INCOME"),409);
  var saved=categories.findById(target.get("id").asLong()).orElseThrow();
  assertEquals("New",saved.getName());
  assertEquals("EXPENSE",saved.getType().name());
 }

 @Test void anotherUserCannotRenameCategory()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String other=register(email()).get("accessToken").asString();
  var target=post("categories",jwt,categoryBody("Owner","EXPENSE"),201);
  call("PUT","categories/"+target.get("id").asLong(),other,categoryBody("Changed","EXPENSE"),403);
  assertEquals("Owner",categories.findById(target.get("id").asLong()).orElseThrow().getName());
 }

 @Test void bothReminderJobsRunDailyAtNineInKolkata()throws Exception {
  int registeredDailyJobs=0;
  for(var scheduled:scheduledTasks.getScheduledTasks()){
   if(scheduled.getTask() instanceof org.springframework.scheduling.config.CronTask cron && cron.getExpression().equals("0 0 9 * * *")){
    registeredDailyJobs++;
    Instant before=Instant.parse("2026-12-31T03:29:59Z");
    for(Instant expected:List.of(before.plusSeconds(1),before.plusSeconds(86401))){
     var context=new org.springframework.scheduling.support.SimpleTriggerContext(Clock.fixed(before,ZoneOffset.UTC));
     assertEquals(expected,cron.getTrigger().nextExecution(context));
     before=expected;
    }
   }
  }
  assertEquals(2,registeredDailyJobs);
  for(String method:List.of("processBudgetWarnings","processBillReminders")){
   var schedule=ReminderScheduler.class.getMethod(method)
     .getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
   assertEquals("Asia/Kolkata",schedule.zone());
   assertEquals("0 0 9 * * *",schedule.cron());
  }
 }

 @Test void billFrequenciesAdvanceOneOccurrenceAndKeepPaymentHistory()throws Exception {
  String jwt=register(email()).get("accessToken").asString(),other=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  long category=post("categories",jwt,Map.of("name","Recurring expenses","type","EXPENSE","active",true),201).get("id").asLong();
  List<Map<String,String>> examples=List.of(
    Map.of("name","Weekly boundary","frequency","WEEKLY","due","2024-12-29","next","2025-01-05"),
    Map.of("name","Monthly leap boundary","frequency","MONTHLY","due","2024-01-31","next","2024-02-29"),
    Map.of("name","Quarterly year boundary","frequency","QUARTERLY","due","2024-10-31","next","2025-01-31"),
    Map.of("name","Yearly leap boundary","frequency","YEARLY","due","2024-02-29","next","2025-02-28"));
  for(Map<String,String> example:examples){
   var bill=post("bills",jwt,Map.of("name",example.get("name"),"categoryId",category,"amount",12,
     "frequency",example.get("frequency"),"nextDueDate",example.get("due"),"active",true),201);
   assertEquals(example.get("due"),bill.get("nextDueDate").asString());
   assertEquals(category,bill.get("categoryId").asLong());
   assertEquals("OVERDUE",bill.get("dueStatus").asString());
   boolean overdueFound=false;
   for(JsonNode overdueBill:get("bills/overdue",jwt,200))
    if(overdueBill.get("id").asString().equals(bill.get("id").asString()))overdueFound=true;
   assertTrue(overdueFound);
   String paymentPath="bills/"+bill.get("id").asLong()+"/payments";
   var paid=post(paymentPath,jwt,Map.of("dueDate",example.get("due")),200);
   assertEquals(example.get("next"),paid.get("nextDueDate").asString());
   var history=get(paymentPath,jwt,200);
   assertEquals(1,history.size());
   assertEquals(example.get("due"),history.get(0).get("dueDate").asString());
   assertEquals(today,history.get(0).get("transactionDate").asString());
   get(paymentPath,other,404);
  }

  var monthly=post("bills",jwt,Map.of("name","Chained month end","categoryId",category,"amount",3,
    "frequency","MONTHLY","nextDueDate","2024-01-31","active",true),201);
  post("bills/"+monthly.get("id").asLong()+"/payments",jwt,Map.of("dueDate","2024-01-31"),200);
  var second=post("bills/"+monthly.get("id").asLong()+"/payments",jwt,Map.of("dueDate","2024-02-29"),200);
  assertEquals("2024-03-29",second.get("nextDueDate").asString());
  var update=new HashMap<String,Object>(Map.of("name","Chained month end","categoryId",category,"amount",3,
    "frequency","MONTHLY","nextDueDate","2024-03-29","reminderDays",0,"active",false));
  call("PUT","bills/"+monthly.get("id").asLong(),jwt,update,200);
  assertEquals(2,get("bills/"+monthly.get("id").asLong()+"/payments",jwt,200).size());
  JsonNode savedBills=get("bills",jwt,200);
  boolean archivedFound=false;
  for(JsonNode saved:savedBills)if(saved.get("id").asString().equals(monthly.get("id").asString())){
   archivedFound=true;assertEquals("INACTIVE",saved.get("dueStatus").asString());
  }
  assertTrue(archivedFound);
  for(JsonNode upcoming:get("bills/upcoming",jwt,200))
   assertNotEquals(monthly.get("id").asString(),upcoming.get("id").asString());
 }

 @Test void billPaymentsRollbackOnInvalidOccurrenceAndRemindersDeduplicateStages()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String today=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  LocalDate current=LocalDate.parse(today);
  long category=post("categories",jwt,Map.of("name","Bill fixtures","type","EXPENSE","active",true),201).get("id").asLong();
  var bill=post("bills",jwt,Map.of("name","Overdue fixture","categoryId",category,"amount",10,
    "frequency","MONTHLY","nextDueDate",current.minusDays(1).toString(),"active",true),201);
  var invalid=Map.of("dueDate",current.toString());
  post("bills/"+bill.get("id").asLong()+"/payments",jwt,invalid,400);
  assertEquals(0,get("dashboard/summary",jwt,200).get("periodExpenses").asInt());
  assertEquals(0,get("bills/"+bill.get("id").asLong()+"/payments",jwt,200).size());
  JsonNode unchangedBills=get("bills",jwt,200);
  for(JsonNode saved:unchangedBills)if(saved.get("id").asString().equals(bill.get("id").asString()))
   assertEquals(current.minusDays(1).toString(),saved.get("nextDueDate").asString());
  post("bills/"+bill.get("id").asLong()+"/payments",jwt,Map.of("dueDate",current.minusDays(1).toString()),200);
  post("bills/"+bill.get("id").asLong()+"/payments",jwt,Map.of("dueDate",current.minusDays(1).toString()),409);
  assertEquals(10,get("dashboard/summary",jwt,200).get("periodExpenses").asInt());

  post("bills",jwt,Map.of("name","Due today fixture","categoryId",category,"amount",5,"frequency","WEEKLY",
    "nextDueDate",today,"reminderDays",0,"active",true),201);
  post("bills",jwt,Map.of("name","Still overdue fixture","categoryId",category,"amount",4,"frequency","MONTHLY",
    "nextDueDate",current.minusDays(3).toString(),"reminderDays",0,"active",true),201);
  post("bills",jwt,Map.of("name","Upcoming fixture","categoryId",category,"amount",6,"frequency","YEARLY",
    "nextDueDate",current.plusDays(1).toString(),"reminderDays",1,"active",true),201);
  post("bills",jwt,Map.of("name","Inactive fixture","categoryId",category,"amount",7,"frequency","MONTHLY",
    "nextDueDate",today,"reminderDays",0,"active",false),201);
  post("budgets",jwt,Map.of("name","Overspent fixture","limitAmount",5,"startDate",today,
    "endDate",today,"warningPercentage",80),201);
  for(int i=0;i<2;i++){scheduler.processBudgetWarnings();scheduler.processBillReminders();}
  var notifications=get("notifications",jwt,200);
  assertEquals(4,notifications.size());
  Set<String> titles=new HashSet<>();
  for(JsonNode notice:notifications){
   titles.add(notice.get("title").asString());
   assertEquals(notice.get("title").asString().startsWith("Budget")?"/budgets":"/bills",notice.get("link").asString());
  }
  assertTrue(titles.contains("Overdue bill: Still overdue fixture"));
  assertTrue(titles.contains("Bill due today: Due today fixture"));
  assertTrue(titles.contains("Upcoming bill: Upcoming fixture"));
  assertTrue(titles.contains("Budget overspent: Overspent fixture"));
  assertFalse(notifications.toString().contains("Inactive fixture"));
 }

 @Test void financeWorkflowBalancesAndReportContents() throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String date=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  call("PUT","profile",jwt,Map.of("occupation","STUDENT","currency","INR","onboardingCompleted",true),200);
  post("income-sources",jwt,Map.of("sourceName","Expected only","expectedAmount",10000,"frequency","MONTHLY","primary",true,"active",true),201);
  long income=post("categories",jwt,Map.of("name","Income","type","INCOME","active",true),201).get("id").asLong();
  long expense=post("categories",jwt,Map.of("name","Expense","type","EXPENSE","active",true),201).get("id").asLong();
  post("transactions",jwt,Map.of("categoryId",income,"type","INCOME","amount","100.25","description","Recorded income","transactionDate",date),201);
  post("transactions",jwt,Map.of("categoryId",expense,"type","EXPENSE","amount","10.25","description","=Safe test","transactionDate",date),201);
  var goal=post("savings-goals",jwt,Map.of("name","Reserve","targetAmount",20),201);
  String contributions="savings-goals/"+goal.get("id").asLong()+"/contributions";
  var contribution=post(contributions,jwt,Map.of("amount",20,"contributionDate",date),201);
  post("budgets",jwt,Map.of("name","Overall","limitAmount",50,"startDate",date,"endDate",date,"warningPercentage",80),201);
  post("budgets",jwt,Map.of("name","Food","categoryId",expense,"limitAmount",30,"startDate",date,"endDate",date,"warningPercentage",80),201);
  assertEquals(39.75,get("allowance",jwt,200).get("remainingBudget").asDouble(),0.001);
  var bill=post("bills",jwt,Map.of("name","Bill","categoryId",expense,"amount",5,"frequency","MONTHLY","nextDueDate",date,"active",true),201);
  String payments="bills/"+bill.get("id").asLong()+"/payments";
  post(payments,jwt,Map.of("dueDate",date),200);
  post(payments,jwt,Map.of("dueDate",date),409);
  var totals=get("dashboard/summary",jwt,200);
  assertEquals(100.25,totals.get("periodIncome").asDouble(),0.001);
  assertEquals(15.25,totals.get("periodExpenses").asDouble(),0.001);
  assertEquals(85,totals.get("periodNetCashFlow").asInt());
  assertEquals(20,totals.get("currentAllocatedSavings").asInt());
  assertEquals(85,totals.get("currentCashBalance").asInt());
  assertEquals(65,totals.get("currentAvailableCash").asInt());
  assertEquals(1,get(contributions,jwt,200).size());
  call("DELETE",contributions+"/"+contribution.get("id").asLong(),jwt,null,204);
  for(String type:List.of("INCREASING","REVERSE","FIXED","CUSTOM")){
   Map<String,Object> request=new HashMap<>(Map.of("name",type,"challengeType",type,"startDate",date,"durationDays",2,"baseAmount",5,"stepAmount",1,"targetAmount",5));
   if(type.equals("CUSTOM"))request.put("customSchedule",List.of(Map.of("dayNumber",1,"plannedAmount",5)));
   var challenge=post("challenges",jwt,request,201);
   String path="challenges/"+challenge.get("id").asLong();
   var entry=post(path+"/entries",jwt,Map.of("dayNumber",1,"savingDate",date,"savedAmount",5),200);
   assertEquals("COMPLETED",get(path,jwt,200).get("status").asString());
   call("DELETE",path+"/entries/"+entry.get("id").asLong(),jwt,null,204);
   assertEquals("ACTIVE",get(path,jwt,200).get("status").asString());
  }
  String range="?from="+date+"&to="+date;
  var csv=call("GET","reports/csv"+range,jwt,null,200);
  assertTrue(csv.headers().firstValue("content-disposition").orElseThrow().contains(".csv"));
  assertTrue(new String(csv.body(),java.nio.charset.StandardCharsets.UTF_8).contains("'=Safe test"));
  var pdf=call("GET","reports/pdf"+range,jwt,null,200);
  var reader=new com.lowagie.text.pdf.PdfReader(pdf.body());
  try {
   String content=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1).replaceAll("\\s+"," ");
   for(String expected:List.of("RupeeFlow Financial Report","Recorded income","100.25","10.25"))
    assertTrue(content.contains(expected),content);
  } finally {reader.close();}
 }

 @Test void dateFilteredAnalyticsAndReportExportsReconcileByOwner()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String other=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  LocalDate from=today.minusMonths(2).withDayOfMonth(1);
  long incomeCategory=post("categories",jwt,categoryBody("Filtered income","INCOME"),201).get("id").asLong();
  long food=post("categories",jwt,categoryBody("Filtered food","EXPENSE"),201).get("id").asLong();
  long travel=post("categories",jwt,categoryBody("Filtered travel","EXPENSE"),201).get("id").asLong();
  var source=post("income-sources",jwt,Map.of("sourceName","Contract income","expectedAmount",300,
    "frequency","MONTHLY","primary",true,"active",true),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","incomeSourceId",source.get("id").asLong(),
    "amount",100,"description","Source-linked income","transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",incomeCategory,"type","INCOME","amount",50,
    "description","Bonus, \"quoted\"","transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",food,"type","EXPENSE","amount",25,
    "description","=2+3","transactionDate",today.toString()),201);
  post("transactions",jwt,Map.of("categoryId",travel,"type","EXPENSE","amount",75,
    "description","Travel","transactionDate",today.toString()),201);
  var goal=post("savings-goals",jwt,Map.of("name","Filtered reserve","targetAmount",1000),201);
  post("savings-goals/"+goal.get("id").asLong()+"/contributions",jwt,
    Map.of("amount",7,"contributionDate",today.toString()),201);
  post("budgets",jwt,Map.of("name","Filtered overall","limitAmount",200,
    "startDate",today.withDayOfMonth(1).toString(),"endDate",today.withDayOfMonth(today.lengthOfMonth()).toString(),
    "warningPercentage",80),201);
  post("budgets",jwt,Map.of("name","Filtered food","categoryId",food,"limitAmount",50,
    "startDate",today.withDayOfMonth(1).toString(),"endDate",today.withDayOfMonth(today.lengthOfMonth()).toString(),
    "warningPercentage",75),201);
  var archivedFood=new HashMap<>(categoryBody("Filtered food","EXPENSE"));
  archivedFood.put("active",false);
  assertFalse(json.readTree(call("PUT","categories/"+food,jwt,archivedFood,200).body()).get("active").asBoolean());

  String range="?from="+from+"&to="+today;
  JsonNode overview=get("analytics/overview"+range,jwt,200);
  assertEquals(150,overview.get("periodIncome").asInt());
  assertEquals(100,overview.get("periodExpenses").asInt());
  assertEquals(50,overview.get("periodNetCashFlow").asInt());
  assertEquals(7,overview.get("periodSavingsContributions").asInt());
  assertEquals(50,overview.get("currentCashBalance").asInt());
  assertEquals(7,overview.get("currentAllocatedSavings").asInt());
  assertEquals(43,overview.get("currentAvailableCash").asInt());
  assertEquals(from.toString(),overview.get("from").asString());
  assertEquals(today.toString(),overview.get("to").asString());
  assertEquals(100,overview.get("incomeBySource").get(0).get("amount").asInt());
  assertEquals(50,overview.get("unassignedIncome").asInt());

  JsonNode categoriesForPeriod=get("analytics/categories"+range,jwt,200);
  assertEquals(2,categoriesForPeriod.size());
  assertEquals("Filtered travel",categoriesForPeriod.get(0).get("categoryName").asString());
  assertEquals(75,categoriesForPeriod.get(0).get("percentage").asInt());
  assertEquals("Filtered food",categoriesForPeriod.get(1).get("categoryName").asString());
  assertEquals(25,categoriesForPeriod.get(1).get("percentage").asInt());
  JsonNode monthly=get("analytics/monthly"+range,jwt,200);
  assertEquals(3,monthly.size());
  assertEquals(0,monthly.get(0).get("income").asInt());
  assertEquals(0,monthly.get(1).get("expenses").asInt());
  assertEquals(150,monthly.get(2).get("income").asInt());
  assertEquals(100,monthly.get(2).get("expenses").asInt());
  assertEquals(7,monthly.get(2).get("savingsContributions").asInt());
  assertEquals(monthly.toString(),get("analytics/trends"+range,jwt,200).toString());
  assertEquals(2,overview.get("budgetUtilization").size());
  JsonNode overallBudget=null,categoryBudget=null;
  for(JsonNode budget:overview.get("budgetUtilization")){
   if(budget.get("scope").asString().equals("OVERALL"))overallBudget=budget;
   else categoryBudget=budget;
  }
  assertNotNull(overallBudget);assertEquals(100,overallBudget.get("spent").asInt());
  assertEquals(50,overallBudget.get("utilizationPercentage").asInt());
  assertNotNull(categoryBudget);assertEquals(25,categoryBudget.get("spent").asInt());
  assertEquals(50,categoryBudget.get("utilizationPercentage").asInt());

  JsonNode comparison=get("income-sources/comparison"+range,jwt,200);
  assertEquals(150,comparison.get("actualIncome").asInt());
  assertEquals(50,comparison.get("unassignedActualIncome").asInt());
  JsonNode sourceComparison=comparison.get("sources").get(0);
  assertEquals("AVAILABLE",sourceComparison.get("expectedStatus").asString());
  assertEquals(100,sourceComparison.get("actualIncome").asInt());
  assertTrue(sourceComparison.get("expectedIncome").asDouble()>0);

  List<List<String>> csv=parseCsv(new String(call("GET","reports/csv"+range,jwt,null,200).body(),java.nio.charset.StandardCharsets.UTF_8));
  assertEquals(5,csv.size());
  assertEquals(List.of("Date","Type","Category","Description","Amount"),csv.get(0));
  assertEquals(150,csv.subList(1,csv.size()).stream().filter(row->row.get(1).equals("INCOME"))
    .map(row->new java.math.BigDecimal(row.get(4))).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add).intValue());
  assertEquals(100,csv.subList(1,csv.size()).stream().filter(row->row.get(1).equals("EXPENSE"))
    .map(row->new java.math.BigDecimal(row.get(4))).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add).intValue());
  assertTrue(csv.stream().anyMatch(row->row.size()>3&&row.get(3).equals("'=2+3")));
  assertTrue(csv.stream().anyMatch(row->row.size()>3&&row.get(3).equals("Bonus, \"quoted\"")));

  var pdf=call("GET","reports/pdf"+range,jwt,null,200);
  var reader=new com.lowagie.text.pdf.PdfReader(pdf.body());
  try {
   String content=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1).replaceAll("\\s+"," ");
   for(String expected:List.of("RupeeFlow Financial Report","Generated:","Recorded income","150.00","100.00",
     "Current cash balance","Current available cash","Expense by category","Filtered food","25.00%","Page 1"))
    assertTrue(content.contains(expected),content);
  } finally {reader.close();}

  String noData=other;
  JsonNode isolated=get("analytics/overview"+range,noData,200);
  assertEquals(0,isolated.get("periodIncome").asInt());
  assertEquals(0,isolated.get("periodExpenses").asInt());
  assertEquals(0,isolated.get("budgetUtilization").size());
  assertEquals(1,parseCsv(new String(call("GET","reports/csv"+range,noData,null,200).body(),
    java.nio.charset.StandardCharsets.UTF_8)).size());
  var emptyPdf=call("GET","reports/pdf"+range,noData,null,200);
  var emptyReader=new com.lowagie.text.pdf.PdfReader(emptyPdf.body());
  try {
   String content=new com.lowagie.text.pdf.parser.PdfTextExtractor(emptyReader).getTextFromPage(1).replaceAll("\\s+"," ");
   assertTrue(content.contains("No transactions found"),content);
   assertTrue(content.contains("INR 0.00"),content);
  } finally {emptyReader.close();}

  get("analytics/overview?from="+from,jwt,400);
  get("analytics/monthly?from="+today.plusDays(1)+"&to="+today.plusDays(1),jwt,400);
  get("analytics/categories?from="+today+"&to="+from,jwt,400);
 }

 @Test void csvPreservesMultilineTextAndNeutralizesSpreadsheetPrefixes() throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String date=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  long category=post("categories",jwt,categoryBody("@Planning","EXPENSE"),201).get("id").asLong();
  String ordinary="Caf?, \"quoted\"\nsecond line";
  var descriptions=List.of(ordinary,"+12","-12","  =12","@Planning","\t12","\r12");
  for(String description:descriptions){
   post("transactions",jwt,Map.of("categoryId",category,"type","EXPENSE","amount",1,
      "description",description,"transactionDate",date),201);
  }
  var response=call("GET","reports/csv?from="+date+"&to="+date,jwt,null,200);
  var rows=parseCsv(new String(response.body(),java.nio.charset.StandardCharsets.UTF_8));
  assertEquals(descriptions.size()+1,rows.size());
  var actual=new HashSet<String>();
  for(var row:rows.subList(1,rows.size())){
   assertEquals(5,row.size());assertEquals("'@Planning",row.get(2));actual.add(row.get(3));
  }
  for(String description:descriptions)assertTrue(actual.contains(description.equals(ordinary)?ordinary:"'"+description));
 }

 @Test void pdfReportWrapsLongDescriptionsAndRepeatsPageHeaders()throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  long expense=post("categories",jwt,categoryBody("Long report expense","EXPENSE"),201).get("id").asLong();
  String longText="long description segment ".repeat(9);
  for(int i=1;i<=70;i++){
   String description=("Transaction detail "+i+" "+longText).substring(0,Math.min(250,("Transaction detail "+i+" "+longText).length()));
   post("transactions",jwt,Map.of("categoryId",expense,"type","EXPENSE","amount",1,
     "description",description,"transactionDate",today.toString()),201);
  }
  String range="?from="+today+"&to="+today;
  var csv=call("GET","reports/csv"+range,jwt,null,200);
  var rows=parseCsv(new String(csv.body(),java.nio.charset.StandardCharsets.UTF_8));
  assertEquals(71,rows.size());
  assertEquals(70,rows.stream().skip(1).map(row->row.get(3)).distinct().count());
  for(String format:List.of("csv","pdf")){
   call("GET","reports/"+format+range,null,null,401);
   call("GET","reports/"+format+"?from="+today+"&to="+today.minusDays(1),jwt,null,400);
  }
  var pdf=call("GET","reports/pdf?from="+today+"&to="+today,jwt,null,200);
  var reader=new com.lowagie.text.pdf.PdfReader(pdf.body());
  try {
   assertTrue(reader.getNumberOfPages()>1);
   StringBuilder text=new StringBuilder();
   for(int page=1;page<=reader.getNumberOfPages();page++){
    String pageText=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(page).replaceAll("\\s+"," ");
    assertTrue(pageText.contains("Date"),"Missing repeated transaction table header on page "+page);
    assertTrue(pageText.contains("Page "+page),"Missing page number "+page);
    text.append(pageText);
   }
   assertTrue(text.toString().contains("Transaction detail 70"));
  } finally {reader.close();}
 }

 @Test void financialReadsAndReminders()throws Exception {
  String jwt=register(email()).get("accessToken").asString(),other=register(email()).get("accessToken").asString();
  String date=LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
  long category=post("categories",jwt,Map.of("name","Food","type","EXPENSE","active",true),201).get("id").asLong();
  var tx=new HashMap<String,Object>(Map.of("categoryId",category,"type","EXPENSE","amount",80,"description","Lunch","transactionDate",date));
  long id=post("transactions",jwt,tx,201).get("id").asLong();
  assertEquals("Food",get("transactions/"+id,jwt,200).get("categoryName").asString());
  get("transactions/"+id,other,404);
  assertEquals(1,get("transactions?type=EXPENSE&search=lUnCh",jwt,200).get("content").size());
  assertEquals(0,get("transactions?search=Lunch",other,200).get("content").size());
  assertEquals(id,get("dashboard/recent-transactions",jwt,200).get(0).get("id").asLong());
  String range="?from="+date+"&to="+date;
  assertTrue(new String(call("GET","reports/csv"+range,jwt,null,200).body()).contains("Lunch"));
  assertTrue(new String(call("GET","reports/pdf"+range,jwt,null,200).body(),0,4).equals("%PDF"));
  get("reports/csv",jwt,400);get("transactions?page=-1",jwt,400);get("transactions?sort=unknown",jwt,400);
  get("transactions?from=2026-02-01&to=2026-01-01",jwt,400);
  tx.put("amount",0);assertTrue(post("transactions",jwt,tx,400).get("fieldErrors").has("amount"));
  tx.put("type","invalid");post("transactions",jwt,tx,400);
  assertTrue(post("bills",jwt,Map.of("name","Missing fields"),400).get("fieldErrors").has("categoryId"));
  LocalDate tomorrow=LocalDate.parse(date).plusDays(1);
  var bill=new HashMap<String,Object>(Map.of("name","Rent","categoryId",category,"amount",10,
    "frequency","MONTHLY","nextDueDate",tomorrow.toString(),"reminderDays",1,"active",true));
  post("bills",jwt,bill,201);
  bill.put("nextDueDate",tomorrow.plusDays(1).toString());
  bill.put("name","Outside window");
  post("bills",jwt,bill,201);
  var budget=post("budgets",jwt,Map.of("name","Food","limitAmount",100,"startDate",date,"endDate",date,"categoryId",category,"warningPercentage",80),201);
  assertEquals(80,budget.get("spent").asInt());
  post("budgets",jwt,Map.of("name","Below threshold","limitAmount",101,"startDate",date,"endDate",date,"warningPercentage",80),201);
  post("budgets",other,Map.of("name","No spending","limitAmount",100,"startDate",date,"endDate",date,"warningPercentage",80),201);
  for(int i=0;i<2;i++){scheduler.processBudgetWarnings();scheduler.processBillReminders();}
  var notices=get("notifications",jwt,200);assertEquals(2,notices.size());
  assertEquals(0,get("notifications",other,200).size());
  Set<String> titles=new HashSet<>();
  for(var notice:notices){
   assertFalse(notice.get("read").asBoolean());
   titles.add(notice.get("type").asString()+" "+notice.get("title").asString());
   String path="notifications/"+notice.get("id").asLong()+"/read";
   call("PATCH",path,other,null,404);
  }
  assertEquals(Set.of("BUDGET Budget warning: Food","BILL Upcoming bill: Rent"),titles);
  call("PATCH","notifications/read-all",other,null,204);
  for(var notice:get("notifications",jwt,200))assertFalse(notice.get("read").asBoolean());
  long firstId=notices.get(0).get("id").asLong();
  call("PATCH","notifications/"+firstId+"/read",jwt,null,204);
  for(var notice:get("notifications",jwt,200))
   assertEquals(notice.get("id").asLong()==firstId,notice.get("read").asBoolean());
  call("PATCH","notifications/read-all",jwt,null,204);
  scheduler.processBudgetWarnings();
  scheduler.processBillReminders();
  assertEquals(2,get("notifications",jwt,200).size());
  for(var notice:get("notifications",jwt,200))assertTrue(notice.get("read").asBoolean());
 }
}
