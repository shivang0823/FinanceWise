package com.financewise.security;

import com.financewise.entity.User;
import com.financewise.service.AuthService;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads GitHub OAuth2 user attributes, resolves the primary verified email,
 * and provisions or links the corresponding FinanceWise User account.
 */
@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private static final String GITHUB_EMAILS_URL = "https://api.github.com/user/emails";

    private final AuthService authService;
    private final RestClient restClient;

    public CustomOAuth2UserService(AuthService authService) {
        this.authService = authService;
        this.restClient = RestClient.create();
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
            email = fetchPrimaryGitHubEmail(userRequest.getAccessToken().getTokenValue());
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

    private String fetchPrimaryGitHubEmail(String accessToken) {
        try {
            List<Map<String, Object>> emails = restClient.get()
                    .uri(GITHUB_EMAILS_URL)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (emails == null || emails.isEmpty()) {
                return null;
            }

            return emails.stream()
                    .filter(e -> Boolean.TRUE.equals(e.get("primary")) && Boolean.TRUE.equals(e.get("verified")))
                    .map(e -> (String) e.get("email"))
                    .findFirst()
                    .or(() -> emails.stream()
                            .filter(e -> Boolean.TRUE.equals(e.get("verified")))
                            .map(e -> (String) e.get("email"))
                            .findFirst())
                    .or(() -> emails.stream()
                            .map(e -> (String) e.get("email"))
                            .findFirst())
                    .orElse(null);
        } catch (Exception ex) {
            return null;
        }
    }
}
