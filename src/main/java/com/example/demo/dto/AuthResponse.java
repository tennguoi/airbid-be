package com.example.demo.dto;

import com.example.demo.service.AuthService;
import com.example.demo.service.JwtService;

/**
 * The access token returned here must be kept in memory (JS variable)
 * by the frontend - never in localStorage/cookies.
 */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

    public static AuthResponse of(AuthService.LoginResult result) {
        return new AuthResponse(result.accessToken(), JwtService.TOKEN_TYPE, result.expiresIn(),
                UserResponse.from(result.user()));
    }
}
