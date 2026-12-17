package com.rupeeflow.backend.controller;

import org.springframework.web.bind.annotation.*;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public String health() {
        return "RupeeFlow Backend is Running!";
    }
}
