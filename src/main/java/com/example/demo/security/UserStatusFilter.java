package com.example.demo.security;

import com.example.demo.exception.ErrorResponseWriter;
import com.example.demo.entity.UserStatus;
import com.example.demo.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

/**
 * Access tokens live up to 15 minutes, so a locked/disabled account
 * must be enforced against the database per request instead of relying
 * on the claims snapshot inside the JWT.
 */
public class UserStatusFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final ErrorResponseWriter errorResponseWriter;

    public UserStatusFilter(UserRepository userRepository, ErrorResponseWriter errorResponseWriter) {
        this.userRepository = userRepository;
        this.errorResponseWriter = errorResponseWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            UUID userId;
            try {
                userId = UUID.fromString(jwtAuthentication.getToken().getSubject());
            } catch (IllegalArgumentException ex) {
                errorResponseWriter.write(response, HttpStatus.UNAUTHORIZED, "AUTH_UNAUTHENTICATED",
                        "Invalid token subject");
                return;
            }

            Optional<UserStatus> status = userRepository.findStatusById(userId);
            if (status.isEmpty()) {
                errorResponseWriter.write(response, HttpStatus.UNAUTHORIZED, "AUTH_UNAUTHENTICATED",
                        "User no longer exists");
                return;
            }
            if (status.get() == UserStatus.LOCKED) {
                errorResponseWriter.write(response, HttpStatus.FORBIDDEN, "ACCOUNT_LOCKED",
                        "This account is locked");
                return;
            }
            if (status.get() == UserStatus.DISABLED) {
                errorResponseWriter.write(response, HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED",
                        "This account is disabled");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
