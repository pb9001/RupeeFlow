package com.rupeeflow.backend.controller;
import com.rupeeflow.backend.dto.request.AuthDtos.*; import com.rupeeflow.backend.dto.response.AuthResponse; import com.rupeeflow.backend.service.AuthService; import jakarta.validation.Valid; import org.springframework.http.*; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final AuthService auth;
 public AuthController(AuthService auth){this.auth=auth;}
 @PostMapping("/register") public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest r){return ResponseEntity.status(HttpStatus.CREATED).body(auth.register(r));}
 @PostMapping("/login") public AuthResponse login(@Valid @RequestBody LoginRequest r){return auth.login(r);}
 @PostMapping("/refresh") public AuthResponse refresh(@Valid @RequestBody RefreshRequest r){return auth.refresh(r);}
 @PostMapping("/logout") public ResponseEntity<Void> logout(Authentication principal,@Valid @RequestBody LogoutRequest r){auth.logout(Long.valueOf(principal.getName()),r);return ResponseEntity.noContent().build();}
 @PostMapping("/forgot-password") public java.util.Map<String,String> forgot(@Valid @RequestBody ForgotPasswordRequest r){auth.forgotPassword(r);return java.util.Map.of("message","If the account exists, a password reset has been requested.");}
 @PostMapping("/reset-password") public ResponseEntity<Void> reset(@Valid @RequestBody ResetPasswordRequest r){auth.resetPassword(r);return ResponseEntity.ok().build();}
 @PatchMapping("/password") public ResponseEntity<Void> changePassword(Authentication authn,@Valid @RequestBody ChangePasswordRequest r){auth.changePassword(Long.valueOf(authn.getName()),r);return ResponseEntity.noContent().build();}
}
