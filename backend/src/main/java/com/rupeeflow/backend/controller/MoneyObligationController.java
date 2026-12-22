package com.rupeeflow.backend.controller;
import com.rupeeflow.backend.dto.request.MoneyObligationRequest;
import com.rupeeflow.backend.dto.response.MoneyObligationResponse;
import com.rupeeflow.backend.service.MoneyObligationService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/money-obligations")
public class MoneyObligationController {
 private final MoneyObligationService service;
 public MoneyObligationController(MoneyObligationService service){this.service=service;}
 @GetMapping public List<MoneyObligationResponse> list(Authentication a){return service.list(a);}
 @GetMapping("/reminders") public List<MoneyObligationResponse> reminders(Authentication a){return service.reminders(a);}
 @PostMapping public ResponseEntity<MoneyObligationResponse> create(Authentication a,@Valid @RequestBody MoneyObligationRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.create(a,r));}
 @PutMapping("/{id}") public MoneyObligationResponse update(Authentication a,@PathVariable long id,@Valid @RequestBody MoneyObligationRequest r){return service.update(a,id,r);}
 @PostMapping("/{id}/settle") public MoneyObligationResponse settle(Authentication a,@PathVariable long id){return service.settle(a,id);}
}
