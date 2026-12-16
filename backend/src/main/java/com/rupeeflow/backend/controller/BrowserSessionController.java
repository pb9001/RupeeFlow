package com.rupeeflow.backend.controller;

import com.rupeeflow.backend.dto.request.AuthDtos.*;
import com.rupeeflow.backend.dto.response.AuthResponse;
import com.rupeeflow.backend.security.JwtService;
import com.rupeeflow.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping(value="/api/auth/browser", headers="X-RupeeFlow-Session=1")
public class BrowserSessionController {
 private static final String COOKIE="rf_refresh";
 private final AuthService auth;
 private final JwtService jwt;
 private final boolean secure;
 public BrowserSessionController(AuthService auth, JwtService jwt,
     @Value("${rupeeflow.browser.secure}") boolean secure) {
  this.auth=auth;
  this.jwt=jwt;
  this.secure=secure;
 }
 private ResponseCookie cookie(String value, Duration age) {
  return ResponseCookie.from(COOKIE,value).path("/api/auth/browser").httpOnly(true)
    .secure(secure).sameSite("Strict").maxAge(age).build();
 }
 private ResponseEntity<?> session(AuthResponse tokens,HttpStatus status) {
  var claims=jwt.parse(tokens.accessToken()).getPayload();
  Duration lifetime=Duration.between(java.time.LocalDateTime.now(),tokens.refreshExpiresAt());
  return ResponseEntity.status(status).header(HttpHeaders.SET_COOKIE,cookie(tokens.refreshToken(),lifetime).toString())
   .cacheControl(CacheControl.noStore()).body(Map.of("accessToken",tokens.accessToken(),"tokenType","Bearer",
    "expiresInMinutes",tokens.expiresInMinutes(),"sessionId",claims.get("sid",Long.class)));
 }
 @PostMapping("/login")
 @org.springframework.transaction.annotation.Transactional
 public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, @CookieValue(name=COOKIE,required=false) String prior) {
  var result=auth.login(request);
  if(prior!=null) auth.logoutBrowser(prior,null,null);
  return session(result,HttpStatus.OK);
 }
 @PostMapping("/register")
 @org.springframework.transaction.annotation.Transactional
 public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request, @CookieValue(name=COOKIE,required=false) String prior) {
  var result=auth.register(request);
  if(prior!=null) auth.logoutBrowser(prior,null,null);
  return session(result,HttpStatus.CREATED);
 }
 @PostMapping("/refresh")
 public ResponseEntity<?> refresh(@CookieValue(name=COOKIE,required=false) String raw) {
  if(raw==null || raw.isBlank()) throw new BadCredentialsException("Session expired");
  return session(auth.refresh(new RefreshRequest(raw)),HttpStatus.OK);
 }
 @PostMapping("/logout")
 public ResponseEntity<Void> logout(@CookieValue(name=COOKIE,required=false) String raw,
     @RequestParam(required=false) Long sessionId,
     @RequestHeader(value="Authorization",required=false) String authorization) {
  if(raw!=null) auth.logoutBrowser(raw,sessionId,authorization);
  return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE,cookie("",Duration.ZERO).toString())
   .cacheControl(CacheControl.noStore()).build();
 }
}
