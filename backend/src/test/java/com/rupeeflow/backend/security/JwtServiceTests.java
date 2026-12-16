package com.rupeeflow.backend.security;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class JwtServiceTests {
 @Test void generatesAndParsesAccessToken(){JwtService jwt=new JwtService("0123456789abcdef0123456789abcdef",15);String token=jwt.generateAccessToken("user@example.com","USER",1L,2L);assertEquals("user@example.com",jwt.parse(token).getPayload().getSubject());assertEquals("ROLE_USER",jwt.parse(token).getPayload().get("role"));assertEquals(15,jwt.getAccessMinutes());}
 @Test void rejectsModifiedSignature() {
  var jwt=new JwtService(java.util.UUID.randomUUID().toString(),15);
  String token=jwt.generateAccessToken("fixture@example.invalid","USER",1L,2L);
  int start=token.lastIndexOf('.')+1;
  String modified=token.substring(0,start)+(token.charAt(start)=='A'?'B':'A')+token.substring(start+1);
  assertThrows(io.jsonwebtoken.JwtException.class,()->jwt.parse(modified));
 }
 @Test void rejectsShortSecret(){assertThrows(IllegalStateException.class,()->new JwtService("short",15));}
 @Test void rejectsExpiredMalformedAndWrongKey() {
  String key=java.util.UUID.randomUUID().toString();
  var jwt=new JwtService(key,15);
  assertThrows(io.jsonwebtoken.JwtException.class,()->jwt.parse(new JwtService(key,-1).generateAccessToken("a","USER",1L,1L)));
  assertThrows(io.jsonwebtoken.JwtException.class,()->jwt.parse("invalid"));
  String foreign=new JwtService(java.util.UUID.randomUUID().toString(),15).generateAccessToken("a","USER",1L,1L);
  assertThrows(io.jsonwebtoken.JwtException.class,()->jwt.parse(foreign));
 }
}
