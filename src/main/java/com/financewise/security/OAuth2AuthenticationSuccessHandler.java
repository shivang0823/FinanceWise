package com.financewise.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Persists the authenticated OAuth2 SecurityContext into the HTTP session
 * and redirects the browser to the React SPA dashboard.
 */
@Component
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private final SecurityContextRepository securityContextRepository;
    private final String frontendUrl;

    public OAuth2AuthenticationSuccessHandler(
            SecurityContextRepository securityContextRepository,
            @Value("${app.frontend.url:http://localhost:5173}") String frontendUrl
    ) {
        this.securityContextRepository = securityContextRepository;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {
        securityContextRepository.saveContext(SecurityContextHolder.getContext(), request, response);
        response.sendRedirect(frontendUrl + "/dashboard");
    }
}
