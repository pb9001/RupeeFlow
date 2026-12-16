package com.rupeeflow.backend.service;
import com.rupeeflow.backend.dto.request.AuthDtos.*; import com.rupeeflow.backend.dto.response.AuthResponse; import com.rupeeflow.backend.entity.*; import com.rupeeflow.backend.enums.*; import com.rupeeflow.backend.exception.*; import com.rupeeflow.backend.repository.*; import com.rupeeflow.backend.security.*; import org.springframework.beans.factory.annotation.Value; import org.springframework.security.authentication.*; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import java.time.*; import java.util.UUID;
@Service
public class AuthService {
 private final UserRepository users;private final RefreshTokenRepository refreshTokens;private final PasswordResetTokenRepository resetTokens;private final PasswordEncoder encoder;private final AuthenticationManager authManager;private final JwtService jwtService;private final long refreshDays;private final long resetMinutes;
 public AuthService(UserRepository users,RefreshTokenRepository refreshTokens,PasswordResetTokenRepository resetTokens,PasswordEncoder encoder,AuthenticationManager authManager,JwtService jwtService,@Value("${rupeeflow.jwt.refresh-expiration-days:30}")long refreshDays,@Value("${rupeeflow.password-reset.expiration-minutes:30}")long resetMinutes){this.users=users;this.refreshTokens=refreshTokens;this.resetTokens=resetTokens;this.encoder=encoder;this.authManager=authManager;this.jwtService=jwtService;this.refreshDays=refreshDays;this.resetMinutes=resetMinutes;}
 @Transactional public AuthResponse register(RegisterRequest r){
  if(users.existsByEmailIgnoreCase(r.email()))throw new DuplicateResourceException("Email is already registered");
  User u=new User();u.setFullName(r.fullName().trim());u.setEmail(r.email().trim().toLowerCase());u.setPasswordHash(encoder.encode(r.password()));u.setRole(Role.USER);u.setStatus(AccountStatus.ACTIVE);users.save(u);
  return issue(u);
 }
 @Transactional public AuthResponse login(LoginRequest r){
  User u=users.lockByEmail(r.email()).orElseThrow(()->new BadCredentialsException("Invalid credentials"));
  if(u.getStatus()!=AccountStatus.ACTIVE)throw new BadCredentialsException("Invalid credentials");
  try{authManager.authenticate(new UsernamePasswordAuthenticationToken(r.email(),r.password()));}catch(BadCredentialsException e){throw new BadCredentialsException("Invalid credentials");}
  return issue(u);
 }
 @Transactional
 public AuthResponse refresh(RefreshRequest request) {
  String hash = TokenHash.sha256(request.refreshToken());
  Long owner = refreshTokens.ownerOf(hash).orElseThrow(this::invalid);
  User user = users.lockById(owner).orElseThrow(this::invalid);
  RefreshToken row = refreshTokens.findByTokenHash(hash).orElseThrow(this::invalid);
  if (user.getStatus()!=AccountStatus.ACTIVE || row.getRevokedAt()!=null ||
      !row.getExpiresAt().isAfter(LocalDateTime.now())) throw invalid();
  return rotate(user, row);
 }
 private BadCredentialsException invalid() { return new BadCredentialsException("Invalid credentials"); }

 @Transactional
 public void logout(String email,LogoutRequest request) {
  refreshTokens.findByTokenHash(TokenHash.sha256(request.refreshToken()))
    .filter(row -> row.getUser().getEmail().equalsIgnoreCase(email))
    .ifPresent(row -> row.setRevokedAt(LocalDateTime.now()));
 }
 @Transactional
 public void logoutBrowser(String raw,Long expectedId,String authorization) {
  var now=LocalDateTime.now();
  var rowBySecret=refreshTokens.findByTokenHash(TokenHash.sha256(raw));
  if(rowBySecret.isPresent()) {
   var row=rowBySecret.get();
   if(expectedId!=null && !expectedId.equals(row.getId())) throw new BadRequestException("Browser session changed");
   row.setRevokedAt(now);
   return;
  }
  if(expectedId!=null) {
   // During rotation the old cookie can already be stale. Bind this fallback
   // to the same signed session and owner before revoking its replacement.
   if (authorization==null || !authorization.startsWith("Bearer ")) throw invalid();
   try {
    var claims=jwtService.parse(authorization.substring(7)).getPayload();
    if (!expectedId.equals(claims.get("sid",Long.class)) || claims.getExpiration()==null) throw invalid();
    refreshTokens.revokeSession(expectedId,claims.get("uid",Long.class),now);
   } catch (io.jsonwebtoken.JwtException | IllegalArgumentException e) { throw invalid(); }
  }
 }
 @Transactional
 public void changePassword(String email,ChangePasswordRequest request) {
  User user = users.lockByEmail(email).orElseThrow(this::invalid);
  if (!encoder.matches(request.currentPassword(),user.getPasswordHash())) throw new BadRequestException("Current password is incorrect");
  user.setPasswordHash(encoder.encode(request.newPassword()));
  refreshTokens.revokeAll(user.getId(),LocalDateTime.now());
 }
 @Transactional public void forgotPassword(ForgotPasswordRequest r){users.findByEmailIgnoreCase(r.email()).ifPresent(u->{String raw=UUID.randomUUID()+"."+UUID.randomUUID();PasswordResetToken t=new PasswordResetToken();t.setUser(u);t.setTokenHash(TokenHash.sha256(raw));t.setExpiresAt(LocalDateTime.now().plusMinutes(resetMinutes));resetTokens.save(t);});}
 @Transactional public void resetPassword(ResetPasswordRequest r){PasswordResetToken t=resetTokens.findByTokenHash(TokenHash.sha256(r.token())).orElseThrow(()->new BadRequestException("Invalid or expired reset token"));LocalDateTime now=LocalDateTime.now();if(t.getUsedAt()!=null||t.getExpiresAt().isBefore(now))throw new BadRequestException("Invalid or expired reset token");t.setUsedAt(now);resetTokens.save(t);User u=users.lockById(t.getUser().getId()).orElseThrow(this::invalid);refreshTokens.revokeAll(u.getId(),now);u.setPasswordHash(encoder.encode(r.newPassword()));users.save(u);}
 private AuthResponse issue(User user) {
  RefreshToken row = new RefreshToken();
  row.setUser(user);
  row.setExpiresAt(LocalDateTime.now().plusDays(refreshDays));
  return rotate(user,row);
 }
 private AuthResponse rotate(User user,RefreshToken row) {
  String raw = UUID.randomUUID()+"."+UUID.randomUUID();
  row.setTokenHash(TokenHash.sha256(raw));
  refreshTokens.save(row);
  String access = jwtService.generateAccessToken(user.getEmail(),user.getRole().name(),user.getId(),row.getId());
  return new AuthResponse(access,raw,"Bearer",jwtService.getAccessMinutes(),row.getExpiresAt());
 }
 public User currentUser(String email){return users.findByEmailIgnoreCase(email).orElseThrow(()->new ResourceNotFoundException("User not found"));}
}
