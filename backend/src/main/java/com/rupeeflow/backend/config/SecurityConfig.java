package com.rupeeflow.backend.config;
import com.rupeeflow.backend.security.*; import jakarta.servlet.http.*; import org.springframework.context.annotation.*; import org.springframework.http.*; import org.springframework.security.authentication.*; import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity; import org.springframework.security.config.annotation.web.builders.HttpSecurity; import org.springframework.security.config.http.SessionCreationPolicy; import org.springframework.security.crypto.bcrypt.*; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.security.web.*; import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter; import org.springframework.web.cors.*;
import java.time.Instant; import java.util.List;
@Configuration @EnableMethodSecurity
public class SecurityConfig {
 private final JwtService jwtService; private final CustomUserDetailsService userDetailsService;
 public SecurityConfig(JwtService jwtService,CustomUserDetailsService userDetailsService){this.jwtService=jwtService;this.userDetailsService=userDetailsService;}
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
 @Bean AuthenticationManager authenticationManager(org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration c)throws Exception{return c.getAuthenticationManager();}
 @Bean SecurityFilterChain securityFilterChain(HttpSecurity http)throws Exception{
  http.csrf(c->c.disable()).cors(c->c.configurationSource(corsConfigurationSource())).sessionManagement(c->c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.requestMatchers("/api/health","/api/auth/register","/api/auth/login","/api/auth/refresh","/api/auth/forgot-password","/api/auth/reset-password").permitAll().requestMatchers("/api/admin/**").hasRole("ADMIN").anyRequest().authenticated())
   .exceptionHandling(e->e.authenticationEntryPoint((request,response,ex)->writeError(request,response,HttpStatus.UNAUTHORIZED,"Authentication required")).accessDeniedHandler((request,response,ex)->writeError(request,response,HttpStatus.FORBIDDEN,"Access denied")))
   .addFilterBefore(new JwtAuthenticationFilter(jwtService,userDetailsService),UsernamePasswordAuthenticationFilter.class);
  return http.build();
 }
 @Bean CorsConfigurationSource corsConfigurationSource(){CorsConfiguration c=new CorsConfiguration();c.setAllowedOrigins(List.of("http://localhost:5173"));c.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));c.setAllowedHeaders(List.of("Authorization","Content-Type"));c.setAllowCredentials(true);UrlBasedCorsConfigurationSource s=new UrlBasedCorsConfigurationSource();s.registerCorsConfiguration("/**",c);return s;}
 private void writeError(HttpServletRequest request,HttpServletResponse response,HttpStatus status,String message)throws java.io.IOException{response.setStatus(status.value());response.setContentType("application/json");new tools.jackson.databind.ObjectMapper().writeValue(response.getWriter(),new com.rupeeflow.backend.exception.ApiError(Instant.now(),status.value(),message,request.getRequestURI(),null));}
}
