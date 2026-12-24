package com.rupeeflow.backend;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.persistence.EntityManagerFactory;
import com.zaxxer.hikari.HikariDataSource;

class Phase96Measurement extends BackendQaTests {
 @Autowired JdbcTemplate sql;
 @Autowired EntityManagerFactory emf;
 @Autowired HikariDataSource pool;
 @Test void measure() throws Exception {
  assertTrue(pool.getJdbcUrl().startsWith("jdbc:h2:mem:qa"));
  com.rupeeflow.backend.service.AuthService.class.getMethod("logoutBrowser",String.class,Long.class,String.class);
  String address=email(),jwt=register(address).get("accessToken").asString();
  long uid=users.findByEmailNormalizedAndRole(address.toLowerCase(java.util.Locale.ROOT),com.rupeeflow.backend.enums.Role.USER).orElseThrow().getId();
  long cat=post("categories",jwt,categoryBody("RF96 expense","EXPENSE"),201).get("id").asLong();
  sql.update("insert into transactions(user_id,category_id,type,amount,description,transaction_date,created_at,updated_at) select ?,?,'EXPENSE',1,'RF96',current_date,current_timestamp,current_timestamp from system_range(1,5000)",uid,cat);
  sql.update("insert into savings_goals(user_id,name,target_amount,status,created_at,updated_at) select ?,concat('RF96-',x),100,'ACTIVE',current_timestamp,current_timestamp from system_range(1,100)",uid);
  sql.update("insert into savings_contributions(goal_id,amount,contribution_date,created_at) select id,7,current_date,current_timestamp from savings_goals where user_id=? and mod(id,2)=0",uid);
  var stats=emf.unwrap(org.hibernate.SessionFactory.class).getStatistics();stats.setStatisticsEnabled(true);
  var list=get("savings-goals",jwt,200);assertEquals(100,list.size());
  int total=0;for(var g:list)total+=g.get("contributed").asInt();assertEquals(350,total);
  assertEquals(5000,get("transactions?page=39&size=100",jwt,200).get("totalElements").asInt());
  assertEquals(-5000,get("dashboard/summary",jwt,200).get("currentCashBalance").asInt());
  LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
  for(int i=1;i<=10;i++){
   LocalDate day=today.minusDays(i);
   post("budgets",jwt,Map.of("name","RF96 budget "+i,"limitAmount",1000,"startDate",day.toString(),"endDate",day.toString(),"categoryId",cat,"warningPercentage",80),201);
   post("splits",jwt,Map.of("title","RF96 split "+i,"totalAmount",20,"ownerShare",0,"splitType","CUSTOM","expenseDate",today.toString(),"categoryId",cat,"participants",List.of(Map.of("participantName","RF96 participant A","shareAmount",10),Map.of("participantName","RF96 participant B","shareAmount",10))),201);
  }
  for(String path:List.of("savings-goals","transactions?page=39&size=100","dashboard/summary","budgets","splits")){
   for(int i=0;i<5;i++)get(path,jwt,200);
   stats.clear();long[] times=new long[30];
   for(int i=0;i<times.length;i++){long t=System.nanoTime();get(path,jwt,200);times[i]=(System.nanoTime()-t)/1000;}
   Arrays.sort(times);System.out.printf("RF96 %s SQL/request=%d median_us=%d p95_us=%d%n",path,stats.getPrepareStatementCount()/30,times[14],times[28]);
  }
  var workers=Executors.newFixedThreadPool(4);long start=System.nanoTime();
  try{var jobs=new ArrayList<Callable<Integer>>();for(int i=0;i<40;i++)jobs.add(()->get("savings-goals",jwt,200).size());
  for(var f:workers.invokeAll(jobs))assertEquals(100,f.get());}finally{workers.shutdown();}
  var m=pool.getHikariPoolMXBean();
  System.out.printf("RF96 concurrent40_ms=%d heap_used_MiB=%d pool_active=%d idle=%d max=%d%n",(System.nanoTime()-start)/1000000,(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576,m.getActiveConnections(),m.getIdleConnections(),pool.getMaximumPoolSize());
  var plan=sql.queryForObject("explain select id from transactions where user_id=? and transaction_date=current_date order by id desc limit 100",String.class,uid);
  System.out.println("RF96 plan="+plan.replaceAll("\\s+"," "));
 }
}
