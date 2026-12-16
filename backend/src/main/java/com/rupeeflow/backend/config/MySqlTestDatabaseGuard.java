package com.rupeeflow.backend.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("mysql-test")
public class MySqlTestDatabaseGuard implements InitializingBean {
    private static final String REQUIRED_DATABASE = "rupeeflow_test";

    private final JdbcTemplate jdbcTemplate;

    public MySqlTestDatabaseGuard(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void afterPropertiesSet() {
        String database = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        if (!REQUIRED_DATABASE.equals(database)) {
            throw new IllegalStateException("The mysql-test profile requires the rupeeflow_test database");
        }
    }
}
