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
 Map<String,String> account(String email){return Map.of("fullName","QA user","email",email,"password",password);}
 JsonNode register(String email)throws Exception{return post("auth/register",null,account(email),201);}
 Map<String,String> refresh(JsonNode session){return Map.of("refreshToken",session.get("refreshToken").asString());}

 @Test void sessionLifecycle()throws Exception {
  String owner=email(); var session=register(owner); String jwt=session.get("accessToken").asString();
  post("auth/register",null,account(owner),409);
  post("auth/login",null,Map.of("email",owner,"password",password),200);
  for(String address:List.of(owner,email()))
   post("auth/login",null,Map.of("email",address,"password","wrong"),401);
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
  jwt=post("auth/login",null,account(owner),200).get("accessToken").asString();
  call("PATCH","auth/password",jwt,Map.of("currentPassword",password,"newPassword",password+"1"),204);
  post("auth/login",null,Map.of("email",owner,"password",password),401);
 }


 @Test void protectedAdministratorsAndRevokedSessions() throws Exception {
  String adminEmail=email(), secondAdminEmail=email(), memberEmail=email();
  register(adminEmail);
  var admin=users.findByEmailIgnoreCase(adminEmail).orElseThrow();
  admin.setRole(com.rupeeflow.backend.enums.Role.ADMIN);
  users.save(admin);
  String administrator=post("auth/login",null,account(adminEmail),200).get("accessToken").asString();
  register(secondAdminEmail);
  var secondAdmin=users.findByEmailIgnoreCase(secondAdminEmail).orElseThrow();
  secondAdmin.setRole(com.rupeeflow.backend.enums.Role.ADMIN);
  users.save(secondAdmin);
  String secondAdministrator=post("auth/login",null,account(secondAdminEmail),200).get("accessToken").asString();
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
  post("auth/login",null,account(memberEmail),401);
  call("PATCH",status+"ACTIVE",administrator,null,200);
  get("users/me",token,401);
  post("auth/refresh",null,refresh(member),401);
  var fresh=post("auth/login",null,account(memberEmail),200);
  String access=fresh.get("accessToken").asString();
  var passwordUser=users.findByEmailIgnoreCase(memberEmail).orElseThrow();
  assertFalse(password.equals(passwordUser.getPasswordHash()));
  assertTrue(encoder.matches(password,passwordUser.getPasswordHash()));
  call("PATCH","users/me/password",access,Map.of("currentPassword","wrong","newPassword",password+"2"),400);
  call("PATCH","users/me/password",access,Map.of("currentPassword",password,"newPassword",password+"2"),204);
  passwordUser=users.findByEmailIgnoreCase(memberEmail).orElseThrow();
  assertTrue(encoder.matches(password+"2",passwordUser.getPasswordHash()));
  assertFalse(encoder.matches(password,passwordUser.getPasswordHash()));
  get("users/me",access,401);
  post("auth/refresh",null,refresh(fresh),401);
 }

 @Test void adminCategoriesMetricsAndConcurrentDeactivation() throws Exception {
  String address=email();
  register(address);
  var admin=users.findByEmailIgnoreCase(address).orElseThrow();
  admin.setRole(com.rupeeflow.backend.enums.Role.ADMIN);
  users.save(admin);
  String jwt=post("auth/login",null,account(address),200).get("accessToken").asString();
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
  var logout=HttpRequest.newBuilder(URI.create(endpoint+"logout")).header("X-RupeeFlow-Session","1")
    .header("Cookie",rotated.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0])
    .POST(HttpRequest.BodyPublishers.noBody()).build();
  assertTrue(client.send(logout,HttpResponse.BodyHandlers.discarding()).headers().firstValue("Set-Cookie").orElseThrow().contains("Max-Age=0"));
  get("users/me",json.readTree(rotated.body()).get("accessToken").asString(),401);
 }

 @Test void recoveryLifecycle()throws Exception {
  String address=email();register(address);
  assertEquals(post("auth/forgot-password",null,Map.of("email",address),200),
    post("auth/forgot-password",null,Map.of("email",email()),200));
  for(boolean expired:List.of(true,false)){
   String raw=UUID.randomUUID().toString();var token=new PasswordResetToken();
   token.setTokenHash(TokenHash.sha256(raw));token.setUser(users.findByEmailIgnoreCase(address).orElseThrow());
   token.setExpiresAt(LocalDateTime.now().plusHours(expired?-1:1));resets.save(token);
   var body=Map.of("token",raw,"newPassword",password+"2");
   call("POST","auth/reset-password",null,body,expired?400:200);
   call("POST","auth/reset-password",null,body,400);
  }
 }

 @Test void expiredSession()throws Exception {
  String address=email();
  var session=register(address);
  var token=refreshTokens.findByUserIdAndRevokedAtIsNull(users.findByEmailIgnoreCase(address).orElseThrow().getId()).getFirst();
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

 Map<String,Object> categoryBody(String name,String type){
  return Map.of("name",name,"type",type,"active",true);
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
  for(String method:List.of("processBudgetWarnings","processBillReminders")){
   var schedule=ReminderScheduler.class.getMethod(method)
     .getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
   assertEquals("Asia/Kolkata",schedule.zone());
   assertEquals("0 0 9 * * *",schedule.cron());
  }
 }

 @Test void financeWorkflowBalancesAndReportContents() throws Exception {
  String jwt=register(email()).get("accessToken").asString();
  String date=LocalDate.now().toString();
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
  assertEquals(100.25,totals.get("totalIncome").asDouble(),0.001);
  assertEquals(15.25,totals.get("totalExpenses").asDouble(),0.001);
  assertEquals(20,totals.get("allocatedSavings").asInt());
  assertEquals(65,totals.get("availableSpendingBalance").asInt());
  assertEquals(1,get(contributions,jwt,200).size());
  call("DELETE",contributions+"/"+contribution.get("id").asLong(),jwt,null,204);
  for(String type:List.of("INCREASING","REVERSE","FIXED","CUSTOM")){
   var challenge=post("challenges",jwt,Map.of("name",type,"challengeType",type,"startDate",date,"durationDays",2,"baseAmount",5,"stepAmount",1,"targetAmount",5),201);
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
