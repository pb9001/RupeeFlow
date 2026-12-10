package com.rupeeflow.backend.controller;

import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
public class HealthController {

    @GetMapping("/api/health")
    public String health() {
        return "RupeeFlow Backend is Running!";
    }
}