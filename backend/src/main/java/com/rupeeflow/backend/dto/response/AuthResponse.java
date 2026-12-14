package com.rupeeflow.backend.dto.response;
public record AuthResponse(String accessToken,String refreshToken,String tokenType,Long expiresInMinutes, @com.fasterxml.jackson.annotation.JsonIgnore java.time.LocalDateTime refreshExpiresAt){}
