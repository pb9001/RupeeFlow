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
 "rupeeflow.jwt.secret=0123456789abcdef0123456789abcdef"})
class BackendQaTests {
 @LocalServerPort int port;
 @Autowired ObjectMapper json;
 @Autowired ReminderScheduler scheduler;
 @Autowired UserRepository users;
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
  call("PATCH","auth/password",jwt,Map.of("currentPassword",password,"newPassword",password+"1"),204);
  post("auth/login",null,Map.of("email",owner,"password",password),401);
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
