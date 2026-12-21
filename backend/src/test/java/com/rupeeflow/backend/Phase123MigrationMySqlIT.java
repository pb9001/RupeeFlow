package com.rupeeflow.backend;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

/** Read-only migration assertions against the explicitly disposable MySQL test schema after owner-run SQL. */
@ActiveProfiles("mysql-test")
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@TestPropertySource(properties={"spring.datasource.url=jdbc:mysql://localhost:${RF_TEST_PORT:3306}/rupeeflow_test","spring.datasource.username=rupeeflow_test_user"})
@ContextConfiguration(initializers=Phase123MigrationMySqlIT.ConnectionPreflight.class)
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.MOCK,properties={"spring.jpa.hibernate.ddl-auto=validate","spring.sql.init.mode=never"})
class Phase123MigrationMySqlIT {
 public static class ConnectionPreflight implements ApplicationContextInitializer<ConfigurableApplicationContext> {
  @Override public void initialize(ConfigurableApplicationContext context){Phase9MySqlIT.ConnectionPreflight.checkForPhase123(context.getEnvironment());}
 }
 @Autowired JdbcTemplate jdbc;
 @Autowired Environment environment;

 @Test void migratedSchemaPreservesSyntheticIdsOwnershipAndCompositeUniqueness(){
  assertTrue(environment.getProperty("spring.datasource.url","").contains("rupeeflow_test"));
  assertEquals("rupeeflow_test",jdbc.queryForObject("SELECT DATABASE()",String.class));
  assertTrue(jdbc.queryForObject("SELECT CURRENT_USER()",String.class).startsWith("rupeeflow_test_user@"));
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email_normalized<>LOWER(TRIM(email))",Integer.class));
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM (SELECT email_normalized,role FROM users GROUP BY email_normalized,role HAVING COUNT(*)>1) d",Integer.class));
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM transactions t LEFT JOIN users u ON u.id=t.user_id WHERE u.id IS NULL",Integer.class));
  assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM email_operation_locks",Integer.class)>=0);
  var uniqueIndexes=jdbc.queryForList("SELECT index_name,GROUP_CONCAT(column_name ORDER BY seq_in_index) cols FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND non_unique=0 GROUP BY index_name");
  assertTrue(uniqueIndexes.stream().anyMatch(row->"email_normalized,role".equals(row.get("cols"))),"Composite normalized-email/role unique index missing");
  assertFalse(uniqueIndexes.stream().anyMatch(row->"email".equals(row.get("cols"))),"Legacy email-only unique index must be removed");
 }
}
