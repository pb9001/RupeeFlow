package com.rupeeflow.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MySqlTestDatabaseGuardTests {
    @Test
    void allowsOnlyTheDedicatedTestDatabase() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).thenReturn("rupeeflow_test");

        assertDoesNotThrow(() -> new MySqlTestDatabaseGuard(jdbcTemplate).afterPropertiesSet());
    }

    @Test
    void refusesAnyOtherConnectedDatabase() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).thenReturn("rupeeflow");

        assertThrows(IllegalStateException.class,
                () -> new MySqlTestDatabaseGuard(jdbcTemplate).afterPropertiesSet());
    }
}
