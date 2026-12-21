package com.rupeeflow.backend.controller;
import com.rupeeflow.backend.dto.request.AuthDtos.ChangePasswordRequest; import com.rupeeflow.backend.dto.request.CoreDtos.*; import com.rupeeflow.backend.dto.response.CoreDtos.*; import com.rupeeflow.backend.service.*; import jakarta.validation.Valid; import org.springframework.http.*; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.util.List;
@RestController
public class UserAndProfileController {
 private final UserAndProfileService service; private final AuthService authService; private final IncomeComparisonService incomeComparison;
 public UserAndProfileController(UserAndProfileService service,AuthService authService,IncomeComparisonService incomeComparison){this.service=service;this.authService=authService;this.incomeComparison=incomeComparison;}
 @GetMapping("/api/users/me") public UserResponse me(Authentication a){return service.me(a);}
 @PutMapping("/api/users/me") public UserResponse updateMe(Authentication a,@Valid @RequestBody UpdateUserRequest r){return service.updateMe(a,r);}
 @PatchMapping("/api/users/me/password") public ResponseEntity<Void> password(Authentication a,@Valid @RequestBody ChangePasswordRequest r){authService.changePassword(Long.valueOf(a.getName()),r);return ResponseEntity.noContent().build();}
 @DeleteMapping("/api/users/me") public ResponseEntity<Void> deleteMe(Authentication a){service.deleteMe(a);return ResponseEntity.noContent().build();}
 @GetMapping("/api/profile") public ProfileResponse profile(Authentication a){return service.getProfile(a);}
 @PutMapping("/api/profile") public ProfileResponse updateProfile(Authentication a,@Valid @RequestBody ProfileRequest r){return service.putProfile(a,r);}
 @GetMapping("/api/profile/recommendations") public List<String> recommendations(Authentication a){return service.recommendations(a);}
 @GetMapping("/api/income-sources") public List<IncomeSourceResponse> incomeSources(Authentication a){return service.incomeSources(a);}
 @GetMapping("/api/income-sources/comparison") public IncomeComparisonResponse incomeComparison(Authentication a,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate from,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate to){return incomeComparison.compare(a,from,to);}
 @PostMapping("/api/income-sources") public ResponseEntity<IncomeSourceResponse> createIncome(Authentication a,@Valid @RequestBody IncomeSourceRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(service.createIncome(a,r));}
 @PutMapping("/api/income-sources/{id}") public IncomeSourceResponse updateIncome(Authentication a,@PathVariable Long id,@Valid @RequestBody IncomeSourceRequest r){return service.updateIncome(a,id,r);}
 @DeleteMapping("/api/income-sources/{id}") public ResponseEntity<Void> deleteIncome(Authentication a,@PathVariable Long id){service.deleteIncome(a,id);return ResponseEntity.noContent().build();}
}
