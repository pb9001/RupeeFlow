package com.rupeeflow.backend.security;
import io.jsonwebtoken.*; import io.jsonwebtoken.security.Keys; import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Service;
import javax.crypto.SecretKey; import java.nio.charset.StandardCharsets; import java.util.Date;
@Service
public class JwtService {
 private final SecretKey key; private final long accessMinutes;
 public JwtService(@Value("${rupeeflow.jwt.secret}")String secret,@Value("${rupeeflow.jwt.access-expiration-minutes:15}")long accessMinutes){
  if(secret==null||secret.length()<32) throw new IllegalStateException("JWT_SECRET must be at least 32 characters");
  this.key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));this.accessMinutes=accessMinutes;
 }
 public String generateAccessToken(String email,String role,Long userId,Long sessionId){Date now=new Date();Date exp=new Date(now.getTime()+accessMinutes*60000);return Jwts.builder().subject(email).claim("role","ROLE_"+role).claim("uid",userId).claim("sid",sessionId).issuedAt(now).expiration(exp).signWith(key,Jwts.SIG.HS256).compact();}
 public Jws<Claims> parse(String token){var signed=Jwts.parser().verifyWith(key).build().parseSignedClaims(token);if(!"HS256".equals(signed.getHeader().getAlgorithm()))throw new UnsupportedJwtException("Unexpected signing algorithm");return signed;}
 public long getAccessMinutes(){return accessMinutes;}
}
