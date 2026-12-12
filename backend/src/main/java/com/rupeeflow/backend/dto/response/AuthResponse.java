package com.rupeeflow.backend.dto.response;
public record AuthResponse(String accessToken,String refreshToken,String tokenType,Long expiresInMinutes){}
