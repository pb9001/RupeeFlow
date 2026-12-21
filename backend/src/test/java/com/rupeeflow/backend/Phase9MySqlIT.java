package com.rupeeflow.backend;

import com.rupeeflow.backend.dto.request.AdvancedDtos.*;
import com.rupeeflow.backend.service.AdvancedFinancialService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("mysql-test")
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@ContextConfiguration(initializers=Phase9MySqlIT.ConnectionPreflight.class)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
    "spring.datasource.url=jdbc:mysql://localhost:${RF_TEST_PORT:3306}/rupeeflow_test",
    "spring.datasource.username=rupeeflow_test_user", "spring.datasource.password=${DB_TEST_PASSWORD}",
    "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver", "spring.sql.init.mode=never",
    "spring.jpa.hibernate.ddl-auto=validate", "rupeeflow.scheduler.enabled=false", "server.address=127.0.0.1"})
class Phase9MySqlIT {
    public static class ConnectionPreflight implements ApplicationContextInitializer<ConfigurableApplicationContext> {
        @Override public void initialize(ConfigurableApplicationContext context) {
            Environment environment=context.getEnvironment();
            String url=expectedUrl();
            String username="rupeeflow_test_user";
            if (!url.equals(environment.getProperty("spring.datasource.url"))
                    || !username.equals(environment.getProperty("spring.datasource.username"))) {
                throw new IllegalStateException("Phase 9 preflight: unexpected JDBC target or account");
            }
            String password=checkSecret(environment,"DB_TEST_PASSWORD","spring.datasource.password");
            checkSecret(environment,"JWT_TEST_SECRET","rupeeflow.jwt.secret");
            try (var connection=DriverManager.getConnection(url,username,password);
                 var statement=connection.createStatement();
                 var result=statement.executeQuery("SELECT DATABASE(), CURRENT_USER()")) {
                if (!result.next() || !"rupeeflow_test".equals(result.getString(1))
                        || !"rupeeflow_test_user@localhost".equals(result.getString(2))) {
                    throw new IllegalStateException("Phase 9 preflight: unexpected connected database or account");
                }
                assertRestrictedTestGrants(connection);
                assertDisposableDirectory(connection);
            } catch (SQLException failure) {
                throw new IllegalStateException("Phase 9 preflight: direct JDBC failed after checking both process variables and Spring bindings. SQLState="
                        +failure.getSQLState()+" vendorCode="+failure.getErrorCode());
            }
        }

        public static void checkForPhase123(Environment environment) {
            String url=expectedUrl(), username="rupeeflow_test_user";
            if(!url.equals(environment.getProperty("spring.datasource.url"))||!username.equals(environment.getProperty("spring.datasource.username")))
                throw new IllegalStateException("Phase 12.3 preflight: unexpected JDBC target/account");
            String password=checkSecret(environment,"DB_TEST_PASSWORD","spring.datasource.password");
            checkSecret(environment,"JWT_TEST_SECRET","rupeeflow.jwt.secret");
            try(var connection=DriverManager.getConnection(url,username,password);var statement=connection.createStatement();var result=statement.executeQuery("SELECT DATABASE(), CURRENT_USER()")){
                if(!result.next()||!"rupeeflow_test".equals(result.getString(1))||!result.getString(2).startsWith("rupeeflow_test_user@"))
                    throw new IllegalStateException("Phase 12.3 preflight: connected database/account mismatch");
                assertRestrictedTestGrants(connection);
                assertDisposableDirectory(connection);
            }catch(SQLException failure){throw new IllegalStateException("Phase 12.3 preflight JDBC verification failed; SQLState="+failure.getSQLState()+" vendorCode="+failure.getErrorCode());}
        }

        public static String expectedUrl() {
            String port=System.getenv("RF_TEST_PORT");
            if(port==null) return "jdbc:mysql://localhost:3306/rupeeflow_test";
            if(!port.matches("[0-9]{5}") || Integer.parseInt(port)<49152 || Integer.parseInt(port)>65535)
                throw new IllegalStateException("Disposable test port must be in 49152..65535");
            return "jdbc:mysql://localhost:"+port+"/rupeeflow_test";
        }
        private static void assertDisposableDirectory(java.sql.Connection connection) throws SQLException {
            if(System.getenv("RF_TEST_PORT")==null) return;
            String expected=System.getenv("RF_TEST_DATADIR");
            if(expected==null || !expected.replace('\\','/').matches("(?i).*/RupeeFlow-Phase123-[0-9a-f-]{36}/data/?"))
                throw new IllegalStateException("Disposable datadir confirmation missing");
            try(var statement=connection.createStatement();var result=statement.executeQuery("SELECT @@datadir")) {
                if(!result.next() || !java.nio.file.Path.of(expected).toAbsolutePath().normalize().equals(java.nio.file.Path.of(result.getString(1)).toAbsolutePath().normalize()))
                    throw new IllegalStateException("Disposable database directory mismatch");
            }
        }

        private static void assertRestrictedTestGrants(java.sql.Connection connection) throws SQLException {
            boolean hasDatabaseGrant=false;
            try(var statement=connection.createStatement();var grants=statement.executeQuery("SHOW GRANTS")) {
                while(grants.next()) {
                    String grant=grants.getString(1).toLowerCase(Locale.ROOT);
                    boolean usage=grant.matches("(?s)^grant\\s+usage\\s+on\\s+\\*\\.\\*\\s+to\\s+.+$");
                    boolean testSchema=grant.matches("(?s)^grant\\s+.+\\s+on\\s+`?rupeeflow_test`?\\.\\*\\s+to\\s+.+$");
                    if(testSchema) hasDatabaseGrant=true;
                    if((!usage&&!testSchema)||grant.contains("with grant option"))
                        throw new IllegalStateException("MySQL test account has a grant outside the restricted dedicated-schema scope");
                }
            }
            if(!hasDatabaseGrant) throw new IllegalStateException("MySQL test account lacks a database-scoped grant for rupeeflow_test");
        }

        private static String checkSecret(Environment environment,String variable,String property) {
            String value=System.getenv(variable);
            if (value==null || value.isBlank()) {
                throw new IllegalStateException("Phase 9 preflight: "+variable+" absent or blank in Surefire JVM");
            }
            if (!value.equals(environment.getProperty(property))) {
                throw new IllegalStateException("Phase 9 preflight: "+property+" differs from "+variable);
            }
            return value;
        }
    }

    @Autowired JdbcTemplate db;
    @Autowired PlatformTransactionManager manager;
    @Autowired AdvancedFinancialService finance;
    @Autowired EntityManager entities;
    @Autowired ObjectMapper mapper;
    @LocalServerPort int port;
    final List<String> emails = new ArrayList<>();
    final BackendQaTests api = new BackendQaTests() {
        @Override JsonNode register(String email) throws Exception {
            assertTrue(db.queryForList("SELECT id FROM users WHERE email=?", Long.class, email).isEmpty());
            emails.add(email);
            return super.register(email);
        }
    };
    String jwt;
    long user;
    Authentication auth;
    long category;
    final LocalDate day = LocalDate.of(2024,1,31);
    final BillPaymentRequest occurrence = new BillPaymentRequest(day);

    int count(String query, Object... args) { return db.queryForObject(query,Integer.class,args); }

    void identity() {
        assertEquals("rupeeflow_test",db.queryForObject("SELECT DATABASE()",String.class));
        assertEquals("rupeeflow_test_user@localhost",db.queryForObject("SELECT CURRENT_USER()",String.class));
    }

    @BeforeEach void setup() throws Exception {
        identity();
        assertEquals(19,count("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND engine='InnoDB'"));
        assertEquals(24,count("SELECT COUNT(*) FROM information_schema.referential_constraints WHERE constraint_schema=DATABASE()"));
        assertEquals(16,count("SELECT COUNT(*) FROM categories WHERE user_id IS NULL"));
        api.port=port;
        api.json=mapper;
        String email=api.email();
        jwt=api.register(email).get("accessToken").asString();
        user=db.queryForObject("SELECT id FROM users WHERE email=?",Long.class,email);
        auth=new UsernamePasswordAuthenticationToken(String.valueOf(user),null);
        category=db.queryForObject("SELECT id FROM categories WHERE user_id IS NULL AND name='Food'",Long.class);
    }

    @AfterEach void cleanup() {
        if(emails.isEmpty()) return;
        new TransactionTemplate(manager).executeWithoutResult(status -> {
            identity();
            for(String email:emails) {
                for(long id:db.queryForList("SELECT id FROM users WHERE email=? FOR UPDATE",Long.class,email)) {
                    db.update("DELETE s FROM split_settlements s JOIN split_participants p ON p.id=s.participant_id JOIN split_expenses e ON e.id=p.split_expense_id WHERE e.user_id=?",id);
                    db.update("DELETE p FROM split_participants p JOIN split_expenses e ON e.id=p.split_expense_id WHERE e.user_id=?",id);
                    db.update("DELETE p FROM bill_payments p JOIN recurring_bills b ON b.id=p.bill_id WHERE b.user_id=?",id);
                    db.update("DELETE c FROM savings_contributions c JOIN savings_goals g ON g.id=c.goal_id WHERE g.user_id=?",id);
                    for(String table:List.of("split_expenses","recurring_bills","savings_goals","budgets","notifications",
                            "transactions","categories","income_sources","financial_profiles","refresh_tokens","password_reset_tokens"))
                        db.update("DELETE FROM "+table+" WHERE user_id=?",id);
                    assertEquals(1,db.update("DELETE FROM users WHERE id=? AND email=?",id,email));
                }
                assertEquals(0,count("SELECT COUNT(*) FROM users WHERE email=?",email));
            }
        });
    }

    @Test void databaseIntegrity() {
        assertEquals(1,count("SELECT @@SESSION.foreign_key_checks"));
        var keys=db.queryForList("""
            SELECT table_name, column_name, referenced_table_name, referenced_column_name
            FROM information_schema.key_column_usage
            WHERE table_schema=DATABASE() AND referenced_table_schema=DATABASE()
            """);
        assertEquals(24,keys.size());
        for(var key:keys) {
            List<String> names=List.of("table_name","column_name","referenced_table_name","referenced_column_name")
                .stream().map(k->key.get(k).toString()).toList();
            for(String name:names) assertTrue(name.matches("[a-z_]+"));
            String query="SELECT COUNT(*) FROM %s c LEFT JOIN %s p ON c.%s=p.%s WHERE c.%s IS NOT NULL AND p.%s IS NULL"
                .formatted(names.get(0),names.get(2),names.get(1),names.get(3),names.get(1),names.get(3));
            assertEquals(0,count(query),names.toString());
        }
        assertEquals(0,count("SELECT COUNT(*) FROM transactions t JOIN categories c ON c.id=t.category_id WHERE c.user_id<>t.user_id OR t.amount<=0"));
        assertEquals(0,count("SELECT COUNT(*) FROM bill_payments p JOIN recurring_bills b ON b.id=p.bill_id JOIN transactions t ON t.id=p.transaction_id WHERE b.user_id<>t.user_id OR t.type<>'EXPENSE'"));
        assertEquals(0,count("SELECT COUNT(*) FROM split_settlements s JOIN split_participants p ON p.id=s.participant_id JOIN split_expenses e ON e.id=p.split_expense_id JOIN transactions t ON t.id=s.transaction_id WHERE t.user_id<>e.user_id OR t.amount<>s.amount OR t.type<>'INCOME'"));
        assertEquals(0,count("SELECT COUNT(*) FROM split_participants p WHERE p.share_amount<(SELECT COALESCE(SUM(amount),0) FROM split_settlements WHERE participant_id=p.id)"));
        assertEquals(0,count("SELECT COUNT(*) FROM split_expenses e WHERE e.total_amount<>e.owner_share+(SELECT COALESCE(SUM(share_amount),0) FROM split_participants WHERE split_expense_id=e.id)"));
    }
    @Test void reconciliationAndExports() throws Exception { api.dateFilteredAnalyticsAndReportExportsReconcileByOwner(); }
    @Test void goalDeletionAndOwnership() throws Exception { api.goalDeletionReleasesAllocationsWithoutChangingTransactions(); }
    @Test void goalStatusAndCancellation() throws Exception { api.goalStatusTracksTargetAndContributionChangesButPreservesCancellation(); }
    @Test void billHistoryAndMonthEnd() throws Exception { api.billFrequenciesAdvanceOneOccurrenceAndKeepPaymentHistory(); }

    long bill() {
        return finance.createBill(auth,new BillRequest("Synthetic bill",category,new BigDecimal("12.34"),
                com.rupeeflow.backend.enums.BillFrequency.MONTHLY,day,0,true)).id();
    }
    com.rupeeflow.backend.dto.response.AdvancedDtos.SplitResponse split() {
        return finance.createSplit(auth,new SplitRequest("Synthetic split",BigDecimal.TEN,BigDecimal.ZERO,
                com.rupeeflow.backend.enums.SplitType.CUSTOM,day,category,
                List.of(new SplitParticipantRequest("Guest",BigDecimal.TEN))));
    }
    void settle(long split,long participant,String amount) {
        finance.settle(auth,split,participant,new SettlementRequest(new BigDecimal(amount),day,null));
    }
    int ledger(String type) {
        return count("SELECT COUNT(*) FROM transactions WHERE user_id=? AND type=?",user,type);
    }

    List<String> race(Runnable first,Runnable second) throws Exception {
        var barrier=new CyclicBarrier(2);
        try(var pool=Executors.newFixedThreadPool(2)) {
            List<Future<String>> results=new ArrayList<>();
            for(Runnable action:List.of(first,second)) results.add(pool.submit(()->{
                barrier.await(10,TimeUnit.SECONDS);
                try { action.run(); return "accepted"; }
                catch(RuntimeException failure) { return failure.getClass().getSimpleName(); }
            }));
            return List.of(results.get(0).get(40,TimeUnit.SECONDS),results.get(1).get(40,TimeUnit.SECONDS));
        }
    }

    @RepeatedTest(3) void competingSettlements() throws Exception {
        var s=split();
        long p=s.participants().getFirst().id();
        Runnable pay=()->settle(s.id(),p,"7.00");
        assertEquals(Set.of("accepted","BadRequestException"),new HashSet<>(race(pay,pay)));
        assertEquals(1,ledger("INCOME"));
        var result=finance.getSplit(auth,s.id()).participants().getFirst();
        assertEquals(new BigDecimal("7.00"),result.paid());
        assertEquals(new BigDecimal("3.00"),result.pending());
    }

    @Test void validSettlementsReconcile() throws Exception {
        var s=split();
        long p=s.participants().getFirst().id();
        assertEquals(List.of("accepted","accepted"),race(()->settle(s.id(),p,"4.32"),()->settle(s.id(),p,"5.67")));
        assertEquals(2,ledger("INCOME"));
        assertEquals(2,count("SELECT COUNT(*) FROM split_settlements s JOIN transactions t ON t.id=s.transaction_id WHERE s.participant_id=? AND t.user_id=? AND t.amount=s.amount AND t.type='INCOME'",p,user));
        var cash=db.queryForObject("SELECT SUM(IF(type='INCOME',amount,-amount)) FROM transactions WHERE user_id=?",BigDecimal.class,user);
        assertEquals(new BigDecimal("-0.01"),cash);
        assertEquals(0,cash.compareTo(new BigDecimal(api.get("dashboard/summary",jwt,200).get("currentCashBalance").asString())));
    }

    @ParameterizedTest @ValueSource(booleans={true,false})
    void deleteAndSettlement(boolean deleteFirst) throws Exception {
        var s=split();
        long p=s.participants().getFirst().id();
        Runnable delete=()->finance.deleteSplit(auth,s.id());
        Runnable pay=()->settle(s.id(),p,"3");
        var started=new CountDownLatch(1);
        try(var pool=Executors.newSingleThreadExecutor()) {
            var tx=new TransactionTemplate(manager);
            Future<?> other=tx.execute(status->{
                (deleteFirst?delete:pay).run();
                entities.flush();
                var future=pool.submit(() -> tx.executeWithoutResult(otherStatus -> {
                    identity();
                    started.countDown();
                    (deleteFirst ? pay : delete).run();
                }));
                try { assertTrue(started.await(5,TimeUnit.SECONDS)); }
                catch(InterruptedException e) { throw new IllegalStateException(e); }
                return future;
            });
            var error=assertThrows(ExecutionException.class,()->other.get(30,TimeUnit.SECONDS));
            assertEquals(deleteFirst?"ResourceNotFoundException":"DuplicateResourceException",error.getCause().getClass().getSimpleName());
        }
        assertEquals(1,ledger("EXPENSE"));
        assertEquals(deleteFirst?0:1,ledger("INCOME"));
        assertEquals(deleteFirst?0:1,count("SELECT COUNT(*) FROM split_participants WHERE id=?",p));
        assertEquals(deleteFirst?0:1,count("SELECT COUNT(*) FROM split_settlements WHERE participant_id=?",p));
    }

    @Test void competingBillPayments() throws Exception {
        long id=bill();
        Runnable pay=()->finance.payBill(auth,id,occurrence);
        var results=race(pay,pay);
        assertEquals(1,Collections.frequency(results,"accepted"),results.toString());
        assertTrue(results.contains("DuplicateResourceException") || results.contains("BadRequestException"),results.toString());
        assertEquals(1,ledger("EXPENSE"));
        assertEquals(1,count("SELECT COUNT(*) FROM bill_payments p JOIN transactions t ON t.id=p.transaction_id WHERE p.bill_id=? AND t.user_id=? AND t.amount=12.34",id,user));
        assertEquals("2024-02-29",db.queryForObject("SELECT CAST(next_due_date AS CHAR) FROM recurring_bills WHERE id=?",String.class,id));
        finance.deleteBill(auth,id);
        api.post("bills/"+id+"/payments",jwt,Map.of("dueDate","2024-02-29"),400);
        assertEquals(1,finance.billPaymentHistory(auth,id).size());
    }

    @Test void concurrentContributions() throws Exception {
        long id=finance.createGoal(auth,new GoalRequest("Synthetic goal",null,BigDecimal.TEN,null,null)).id();
        Runnable add=()->finance.addContribution(auth,id,new ContributionRequest(new BigDecimal("5.01"),day,null));
        assertEquals(List.of("accepted","accepted"),race(add,add));
        assertEquals(new BigDecimal("10.02"),db.queryForObject("SELECT SUM(amount) FROM savings_contributions WHERE goal_id=?",BigDecimal.class,id));
        var goal=api.get("savings-goals/"+id,jwt,200);
        assertEquals("COMPLETED",goal.get("status").asString());
        assertEquals(100,goal.get("progressPercent").asInt());
    }

    static class InjectedFailure extends RuntimeException {}
    @Test void cleanupAfterFixtureFailure() {
        long billId = bill();
        try {
            assertThrows(InjectedFailure.class, () -> {
                finance.payBill(auth, billId, occurrence);
                assertEquals(1, ledger("EXPENSE"));
                throw new InjectedFailure();
            });
        } finally {
            cleanup();
        }
        assertEquals(0, count("SELECT COUNT(*) FROM bill_payments WHERE bill_id=?", billId));
        assertEquals(0, count("SELECT COUNT(*) FROM recurring_bills WHERE id=?", billId));
        assertEquals(0, count("SELECT COUNT(*) FROM transactions WHERE user_id=?", user));
        assertEquals(0, count("SELECT COUNT(*) FROM users WHERE id=?", user));
    }

    void rollBackAfterFlush(Runnable operation,Runnable inspect) {
        assertThrows(InjectedFailure.class,()->new TransactionTemplate(manager).executeWithoutResult(status->{
            operation.run();
            entities.flush();
            inspect.run();
            throw new InjectedFailure();
        }));
    }
    @Test void flushedFinancialWritesRollBack() {
        var s=split();
        long p=s.participants().getFirst().id();
        rollBackAfterFlush(()->settle(s.id(),p,"3"),()->assertEquals(1,ledger("INCOME")));
        assertEquals(0,ledger("INCOME"));
        assertEquals(0,count("SELECT COUNT(*) FROM split_settlements WHERE participant_id=?",p));
        rollBackAfterFlush(()->finance.deleteSplit(auth,s.id()),()->assertEquals(0,count("SELECT COUNT(*) FROM split_participants WHERE id=?",p)));
        assertEquals(1,count("SELECT COUNT(*) FROM split_expenses WHERE id=?",s.id()));
        assertEquals(1,count("SELECT COUNT(*) FROM split_participants WHERE id=?",p));
        long b=bill();
        rollBackAfterFlush(()->finance.payBill(auth,b,occurrence),()->assertEquals(2,ledger("EXPENSE")));
        assertEquals(1,ledger("EXPENSE"));
        assertEquals(0,count("SELECT COUNT(*) FROM bill_payments WHERE bill_id=?",b));
        assertEquals(day.toString(),db.queryForObject("SELECT CAST(next_due_date AS CHAR) FROM recurring_bills WHERE id=?",String.class,b));
        long g=finance.createGoal(auth,new GoalRequest("Rollback",null,BigDecimal.TEN,null,null)).id();
        finance.addContribution(auth,g,new ContributionRequest(BigDecimal.ONE,day,null));
        rollBackAfterFlush(()->finance.deleteGoal(auth,g),()->assertEquals(0,count("SELECT COUNT(*) FROM savings_contributions WHERE goal_id=?",g)));
        assertEquals(1,count("SELECT COUNT(*) FROM savings_goals WHERE id=?",g));
        assertEquals(1,count("SELECT COUNT(*) FROM savings_contributions WHERE goal_id=?",g));
    }
}
