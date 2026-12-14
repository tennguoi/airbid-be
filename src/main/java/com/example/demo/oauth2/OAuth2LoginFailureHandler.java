package com.example.demo.oauth2;

import com.example.demo.config.AuthProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.oauth2.google.enabled", havingValue = "true")
public class OAuth2LoginFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    public OAuth2LoginFailureHandler(AuthProperties authProperties) {
        setDefaultFailureUrl(authProperties.frontendRedirectUrl() + "?error=oauth2");
    }
}
