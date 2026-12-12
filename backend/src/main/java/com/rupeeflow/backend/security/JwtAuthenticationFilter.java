package com.rupeeflow.backend.security;
import io.jsonwebtoken.Claims; import jakarta.servlet.*; import jakarta.servlet.http.*; import org.springframework.security.authentication.UsernamePasswordAuthenticationToken; import org.springframework.security.core.context.SecurityContextHolder; import org.springframework.security.core.userdetails.UserDetails; import org.springframework.security.web.authentication.WebAuthenticationDetailsSource; import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
public class JwtAuthenticationFilter extends OncePerRequestFilter {
 private final JwtService jwtService; private final CustomUserDetailsService userDetailsService;
 public JwtAuthenticationFilter(JwtService jwtService,CustomUserDetailsService userDetailsService){this.jwtService=jwtService;this.userDetailsService=userDetailsService;}
 @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException {
  String header=request.getHeader("Authorization");
  if(header!=null&&header.startsWith("Bearer ")&&SecurityContextHolder.getContext().getAuthentication()==null){
   try{Claims claims=jwtService.parse(header.substring(7)).getPayload();String email=claims.getSubject();UserDetails details=userDetailsService.loadUserByUsername(email);UsernamePasswordAuthenticationToken auth=new UsernamePasswordAuthenticationToken(details,null,details.getAuthorities());auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));SecurityContextHolder.getContext().setAuthentication(auth);}catch(Exception ignored){}
  }
  chain.doFilter(request,response);
 }
}
