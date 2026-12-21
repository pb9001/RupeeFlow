package com.rupeeflow.backend.dto.request;
import jakarta.validation.constraints.*;
import com.rupeeflow.backend.validation.ValidNormalizedEmail;
public class AuthDtos {
 public record RegisterRequest(@NotBlank @Size(max=100) String fullName,@NotBlank @ValidNormalizedEmail @Size(max=255) String email,@NotBlank @Size(min=8,max=72) String password){}
 public record LoginRequest(@NotBlank @ValidNormalizedEmail @Size(max=255) String email,@NotBlank String password,@NotNull com.rupeeflow.backend.enums.Role role){}
 public record RefreshRequest(@NotBlank String refreshToken){}
 public record LogoutRequest(@NotBlank String refreshToken){}
 public record ForgotPasswordRequest(@NotBlank @ValidNormalizedEmail @Size(max=255) String email,@NotNull com.rupeeflow.backend.enums.Role role){}
 public record ResetPasswordRequest(@NotBlank String token,@NotBlank @Size(min=8,max=72) String newPassword){}
 public record ChangePasswordRequest(@NotBlank String currentPassword,@NotBlank @Size(min=8,max=72) String newPassword){}
}
