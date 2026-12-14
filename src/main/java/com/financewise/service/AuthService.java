package com.financewise.service;

import com.financewise.dto.LoginRequest;
import com.financewise.dto.RegisterRequest;
import com.financewise.dto.UserProfileResponse;
import com.financewise.entity.User;
import com.financewise.exception.ApiException;
import com.financewise.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles user registration, session login/logout, and active user resolution.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @Transactional
    public UserProfileResponse register(
            RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPreferredCurrency(
                request.preferredCurrency() == null || request.preferredCurrency().isBlank()
                        ? "USD"
                        : request.preferredCurrency().trim().toUpperCase()
        );

        User saved = userRepository.save(user);
        authenticateSession(normalizedEmail, request.password(), httpRequest, httpResponse);
        return toProfile(saved);
    }

    public UserProfileResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String normalizedEmail = request.email().trim().toLowerCase();
        authenticateSession(normalizedEmail, request.password(), httpRequest, httpResponse);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));
        return toProfile(user);
    }

    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContext emptyContext = SecurityContextHolder.createEmptyContext();
        SecurityContextHolder.clearContext();
        securityContextRepository.saveContext(emptyContext, httpRequest, httpResponse);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse currentUserProfile(Authentication authentication) {
        if (!isAuthenticated(authentication)) {
            return UserProfileResponse.anonymous();
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .map(this::toProfile)
                .orElseGet(UserProfileResponse::anonymous);
    }

    @Transactional(readOnly = true)
    public User requireCurrentUser(Authentication authentication) {
        if (!isAuthenticated(authentication)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User session is invalid."));
    }

    @Transactional
    public UserProfileResponse updateCurrency(Authentication authentication, String currency) {
        User user = requireCurrentUser(authentication);
        user.setPreferredCurrency(currency.trim().toUpperCase());
        return toProfile(userRepository.save(user));
    }

    private void authenticateSession(
            String email,
            String rawPassword,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, rawPassword)
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
    }

    private boolean isAuthenticated(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private UserProfileResponse toProfile(User user) {
        return new UserProfileResponse(
                true,
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPreferredCurrency()
        );
    }
}
