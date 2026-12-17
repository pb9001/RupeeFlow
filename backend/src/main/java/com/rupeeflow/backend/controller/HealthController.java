package com.rupeeflow.backend.controller;

import org.springframework.web.bind.annotation.*;
import javax.sql.DataSource;
import java.sql.SQLException;
import org.springframework.http.ResponseEntity;

@RestController
public class HealthController {
    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/api/health")
    public ResponseEntity<String> health() {
        try (var connection = dataSource.getConnection()) {
            if (!connection.isValid(5)) {
                return ResponseEntity.status(503).body("RupeeFlow Backend is starting; database is not ready.");
            }
            return ResponseEntity.ok("RupeeFlow Backend is Running!");
        } catch (SQLException ex) {
            return ResponseEntity.status(503).body("RupeeFlow Backend is starting; database is not ready.");
        }
    }
}
