package com.rupeeflow.backend.controller;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class HealthControllerTests {
    @Test
    void healthyDatabaseReturnsPublicOkResponse() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(5)).thenReturn(true);

        var response = new HealthController(dataSource).health();

        assertEquals(200, response.getStatusCode().value());
        assertEquals("RupeeFlow Backend is Running!", response.getBody());
        verify(connection).close();
    }

    @Test
    void unavailableDatabaseReturnsSanitizedServiceUnavailableResponse() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenThrow(new SQLException("internal connection details"));

        var response = new HealthController(dataSource).health();

        assertEquals(503, response.getStatusCode().value());
        assertEquals("RupeeFlow Backend is starting; database is not ready.", response.getBody());
    }
}
