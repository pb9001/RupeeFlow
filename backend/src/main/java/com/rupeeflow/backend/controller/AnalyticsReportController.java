package com.rupeeflow.backend.controller;
import com.rupeeflow.backend.service.AnalyticsAndReportService; import org.springframework.format.annotation.DateTimeFormat; import org.springframework.http.*; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
import java.time.LocalDate; import java.util.*;
@RestController
public class AnalyticsReportController {
 private final AnalyticsAndReportService service;
 public AnalyticsReportController(AnalyticsAndReportService service){this.service=service;}
 @GetMapping("/api/analytics/overview") public Map<String,Object> overview(Authentication a){return service.overview(a);}
 @GetMapping("/api/analytics/monthly") public List<Map<String,Object>> monthly(Authentication a){return service.monthly(a);}
 @GetMapping("/api/analytics/categories") public List<Map<String,Object>> categories(Authentication a){return service.categories(a);}
 @GetMapping("/api/analytics/trends") public List<Map<String,Object>> trends(Authentication a){return service.trends(a);}
 @GetMapping("/api/analytics/insights") public List<String> insights(Authentication a){return service.insights(a);}
 @GetMapping(value="/api/reports/csv",produces="text/csv") public ResponseEntity<byte[]> csv(Authentication a,@RequestParam@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to)throws Exception{byte[] data=service.csv(a,from,to);return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"rupeeflow-"+from+"-"+to+".csv\"").body(data);}
 @GetMapping(value="/api/reports/pdf",produces="application/pdf") public ResponseEntity<byte[]> pdf(Authentication a,@RequestParam@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to)throws Exception{byte[] data=service.pdf(a,from,to);return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"rupeeflow-"+from+"-"+to+".pdf\"").body(data);}
}
