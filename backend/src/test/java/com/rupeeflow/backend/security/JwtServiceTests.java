package com.rupeeflow.backend.security;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class JwtServiceTests {
 @Test void generatesAndParsesAccessToken(){JwtService jwt=new JwtService("0123456789abcdef0123456789abcdef",15);String token=jwt.generateAccessToken("user@example.com","USER",1L);assertEquals("user@example.com",jwt.parse(token).getPayload().getSubject());assertEquals("ROLE_USER",jwt.parse(token).getPayload().get("role"));assertEquals(15,jwt.getAccessMinutes());}
 @Test void rejectsShortSecret(){assertThrows(IllegalStateException.class,()->new JwtService("short",15));}
}
