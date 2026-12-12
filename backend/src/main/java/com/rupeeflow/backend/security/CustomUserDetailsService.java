package com.rupeeflow.backend.security;
import com.rupeeflow.backend.entity.User; import com.rupeeflow.backend.enums.AccountStatus; import com.rupeeflow.backend.repository.UserRepository; import org.springframework.security.core.authority.SimpleGrantedAuthority; import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service; import java.util.List;
@Service
public class CustomUserDetailsService implements UserDetailsService {
 private final UserRepository users;
 public CustomUserDetailsService(UserRepository users){this.users=users;}
 @Override public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
  User u=users.findByEmailIgnoreCase(username).orElseThrow(()->new UsernameNotFoundException("Invalid credentials"));
  return org.springframework.security.core.userdetails.User.withUsername(u.getEmail()).password(u.getPasswordHash())
   .authorities(List.of(new SimpleGrantedAuthority("ROLE_"+u.getRole().name())))
   .disabled(u.getStatus()==AccountStatus.INACTIVE).build();
 }
}
