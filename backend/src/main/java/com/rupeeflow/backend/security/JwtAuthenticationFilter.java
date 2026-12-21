package com.rupeeflow.backend.security;
import io.jsonwebtoken.Claims; import jakarta.servlet.*; import jakarta.servlet.http.*; import org.springframework.security.authentication.UsernamePasswordAuthenticationToken; import org.springframework.security.core.context.SecurityContextHolder; import org.springframework.security.core.userdetails.UserDetails; import org.springframework.security.web.authentication.WebAuthenticationDetailsSource; import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
public class JwtAuthenticationFilter extends OncePerRequestFilter {
 private final JwtService jwtService;
 private final com.rupeeflow.backend.repository.RefreshTokenRepository sessions;
 public JwtAuthenticationFilter(JwtService jwtService, com.rupeeflow.backend.repository.RefreshTokenRepository sessions) {
  this.jwtService=jwtService;
  this.sessions=sessions;
 }
 @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException {
  String header=request.getHeader("Authorization");
  if(header!=null && header.startsWith("Bearer ")) {
   try {
    Claims claims=jwtService.parse(header.substring(7)).getPayload();
    Long sid=claims.get("sid",Long.class), uid=claims.get("uid",Long.class);
    if(sid!=null && uid!=null && claims.getExpiration()!=null && String.valueOf(uid).equals(claims.getSubject()))
     sessions.activePrincipal(sid,uid,java.time.LocalDateTime.now())
      .filter(user -> ("ROLE_"+user.getRole().name()).equals(claims.get("role")))
      .ifPresent(user -> {
      var role=new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_"+user.getRole().name());
      var auth=new UsernamePasswordAuthenticationToken(String.valueOf(user.getId()),null,java.util.List.of(role));
      SecurityContextHolder.getContext().setAuthentication(auth);
     });
   } catch(io.jsonwebtoken.JwtException | IllegalArgumentException invalid) {
    SecurityContextHolder.clearContext();
   }
  }
  chain.doFilter(request,response);
 }
}
