package com.rupeeflow.backend.config;
import com.rupeeflow.backend.security.*; import jakarta.servlet.http.*; import org.springframework.context.annotation.*; import org.springframework.http.*; import org.springframework.security.authentication.*; import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity; import org.springframework.security.config.annotation.web.builders.HttpSecurity; import org.springframework.security.config.http.SessionCreationPolicy; import org.springframework.security.crypto.bcrypt.*; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.security.web.*; import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter; import org.springframework.web.cors.*;
import java.time.Instant; import java.util.List;
@Configuration @EnableMethodSecurity
public class SecurityConfig {
 private final JwtService jwtService; private final com.rupeeflow.backend.repository.RefreshTokenRepository sessions;
 public SecurityConfig(JwtService jwtService,com.rupeeflow.backend.repository.RefreshTokenRepository sessions){this.jwtService=jwtService;this.sessions=sessions;}
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
 @Bean AuthenticationManager authenticationManager(org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration c)throws Exception{return c.getAuthenticationManager();}
 @Bean SecurityFilterChain securityFilterChain(HttpSecurity http)throws Exception{
  // Only /auth/browser uses ambient credentials. Require the non-simple session header
  // for cookie operations; credentialed CORS allows the configured frontend origin only.
  http.headers(h -> h.httpStrictTransportSecurity(s -> s.includeSubDomains(true).maxAgeInSeconds(31536000)))
   // Browser session mutations require the same-site refresh cookie and a custom
   // X-RupeeFlow-Session header. A cross-site form cannot provide that header;
   // requests without it remain subject to Spring Security CSRF protection.
   .csrf(c->c.requireCsrfProtectionMatcher(request ->
      request.getServletPath().startsWith("/api/auth/browser/") &&
      "POST".equals(request.getMethod()) &&
      !"1".equals(request.getHeader("X-RupeeFlow-Session")))).cors(c->c.configurationSource(corsConfigurationSource())).sessionManagement(c->c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.requestMatchers("/api/health","/api/auth/browser/**","/api/auth/register","/api/auth/login","/api/auth/refresh","/api/auth/forgot-password","/api/auth/reset-password").permitAll().requestMatchers("/api/admin/**").hasRole("ADMIN").requestMatchers("/api/users/me","/api/users/me/password","/api/auth/logout","/api/auth/password").authenticated().requestMatchers("/api/**").hasRole("USER").requestMatchers(request -> !request.getRequestURI().startsWith("/api/")).permitAll().anyRequest().authenticated())
   .exceptionHandling(e->e.authenticationEntryPoint((request,response,ex)->writeError(request,response,HttpStatus.UNAUTHORIZED,"Authentication required")).accessDeniedHandler((request,response,ex)->writeError(request,response,HttpStatus.FORBIDDEN,"Access denied")))
   .addFilterBefore(new JwtAuthenticationFilter(jwtService,sessions),UsernamePasswordAuthenticationFilter.class);
  return http.build();
 }
 @org.springframework.beans.factory.annotation.Value("${rupeeflow.browser.origin}") private String trustedOrigin;
 @Bean CorsConfigurationSource corsConfigurationSource(){CorsConfiguration c=new CorsConfiguration();c.setAllowedOrigins(List.of(trustedOrigin));c.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));c.setAllowedHeaders(List.of("Authorization","Content-Type","X-RupeeFlow-Session"));c.setAllowCredentials(true);c.setExposedHeaders(List.of("Content-Disposition"));UrlBasedCorsConfigurationSource s=new UrlBasedCorsConfigurationSource();s.registerCorsConfiguration("/**",c);return s;}
 private void writeError(HttpServletRequest request,HttpServletResponse response,HttpStatus status,String message)throws java.io.IOException{response.setStatus(status.value());response.setContentType("application/json");new tools.jackson.databind.ObjectMapper().writeValue(response.getWriter(),new com.rupeeflow.backend.exception.ApiError(Instant.now(),status.value(),message,request.getRequestURI(),null));}
}
