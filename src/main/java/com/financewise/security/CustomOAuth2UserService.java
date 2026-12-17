package com.financewise.security;

import com.financewise.entity.User;
import com.financewise.service.AuthService;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads GitHub OAuth2 user attributes, resolves the primary verified email
 * (protected by {@link GitHubEmailClient}'s circuit breaker), and provisions
 * or links the corresponding FinanceWise User account.
 */
@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private final AuthService authService;
    private final GitHubEmailClient gitHubEmailClient;

    public CustomOAuth2UserService(AuthService authService, GitHubEmailClient gitHubEmailClient) {
        this.authService = authService;
        this.gitHubEmailClient = gitHubEmailClient;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(userRequest);
        return processGitHubUser(userRequest, oAuth2User);
    }

    OAuth2User processGitHubUser(OAuth2UserRequest userRequest, OAuth2User oAuth2User) {
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        Object rawId = oAuth2User.getAttribute("id");
        String providerId = rawId != null ? String.valueOf(rawId) : oAuth2User.getName();
        String login = oAuth2User.getAttribute("login");
        String name = oAuth2User.getAttribute("name");
        String fullName = (name != null && !name.isBlank()) ? name : login;

        String email = oAuth2User.getAttribute("email");
        if (email == null || email.isBlank()) {
            email = gitHubEmailClient.fetchPrimaryEmail(userRequest.getAccessToken().getTokenValue());
        }
        if (email == null || email.isBlank()) {
            String handle = (login != null && !login.isBlank()) ? login : providerId;
            email = handle + "@users.noreply.github.com";
        }

        User user = authService.findOrCreateOAuthUser(registrationId, providerId, email, fullName);

        Map<String, Object> attributes = new LinkedHashMap<>(oAuth2User.getAttributes());
        attributes.put("email", user.getEmail());

        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                attributes,
                "email"
        );
    }
}
