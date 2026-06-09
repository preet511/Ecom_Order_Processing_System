package com.ecommerce.orderprocessing.controller;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.orderprocessing.dto.response.ApiErrorResponse;
import com.ecommerce.orderprocessing.dto.response.AuthenticatedUserResponse;
import com.ecommerce.orderprocessing.dto.response.OAuthTokenInfoResponse;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String KEYCLOAK_REGISTRATION_ID = "keycloak";

    private final OAuth2AuthorizedClientService authorizedClientService;

    @Value("${app.security.oauth2.enabled:false}")
    private boolean oauthEnabled;

    public AuthController(ObjectProvider<OAuth2AuthorizedClientService> authorizedClientServiceProvider) {
        this.authorizedClientService = authorizedClientServiceProvider.getIfAvailable();
    }

    @GetMapping("/login")
    public ResponseEntity<?> login() {
        if (!oauthEnabled) {
            ApiErrorResponse errorResponse = new ApiErrorResponse(
                    LocalDateTime.now(),
                    HttpStatus.SERVICE_UNAVAILABLE.value(),
                    HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                    "OAuth login is disabled for the current application profile",
                    "/api/v1/auth/login",
                    List.of("Start the application with the oauth profile enabled")
            );
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(errorResponse);
        }

        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, "/oauth2/authorization/keycloak")
                .build();
    }


    @GetMapping("/whoami")
    public Map<String, Object> whoAmI(
            Authentication authentication) {

        return Map.of(
                "authenticationType",
                authentication.getClass().getSimpleName(),

                "principalType",
                authentication.getPrincipal()
                        .getClass()
                        .getSimpleName()
        );
    }


    @GetMapping("/me")
    public ResponseEntity<AuthenticatedUserResponse> currentUser(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return ResponseEntity.ok(AuthenticatedUserResponse.anonymous());
        }

        Object principal = authentication.getPrincipal();
        List<String> authorities = authentication.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .sorted()
                .toList();

        if (principal instanceof OidcUser oidcUser) {
            return ResponseEntity.ok(new AuthenticatedUserResponse(
                    true,
                    authentication.getName(),
                    oidcUser.getPreferredUsername(),
                    oidcUser.getFullName(),
                    oidcUser.getEmail(),
                    oidcUser.getIssuer().toString(),
                    oidcUser.getSubject(),
                    authorities
            ));
        }

        if (principal instanceof OAuth2User oauth2User) {
            return ResponseEntity.ok(new AuthenticatedUserResponse(
                    true,
                    authentication.getName(),
                    oauth2User.getAttribute("preferred_username"),
                    oauth2User.getAttribute("name"),
                    oauth2User.getAttribute("email"),
                    null,
                    null,
                    authorities
            ));
        }

        return ResponseEntity.ok(new AuthenticatedUserResponse(
                true,
                authentication.getName(),
                authentication.getName(),
                authentication.getName(),
                null,
                null,
                null,
                authorities
        ));
    }


    @GetMapping("/token-info")
    public ResponseEntity<?> tokenInfo(Authentication authentication) {
        if (!oauthEnabled) {
            return oauthDisabledResponse("/api/v1/auth/token-info");
        }

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            ApiErrorResponse errorResponse = new ApiErrorResponse(
                    LocalDateTime.now(),
                    HttpStatus.UNAUTHORIZED.value(),
                    HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                    "You must log in before viewing token details",
                    "/api/v1/auth/token-info",
                    List.of("Authenticate through /api/v1/auth/login first")
            );
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
        }

        if (authorizedClientService == null) {
            ApiErrorResponse errorResponse = new ApiErrorResponse(
                    LocalDateTime.now(),
                    HttpStatus.SERVICE_UNAVAILABLE.value(),
                    HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                    "OAuth2 authorized client service is not available in the current application profile",
                    "/api/v1/auth/token-info",
                    List.of("Start the application with the oauth profile enabled")
            );
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(errorResponse);
        }

        OAuth2AuthorizedClient authorizedClient = authorizedClientService.loadAuthorizedClient(
                KEYCLOAK_REGISTRATION_ID,
                authentication.getName()
        );

        if (authorizedClient == null || authorizedClient.getAccessToken() == null) {
            ApiErrorResponse errorResponse = new ApiErrorResponse(
                    LocalDateTime.now(),
                    HttpStatus.NOT_FOUND.value(),
                    HttpStatus.NOT_FOUND.getReasonPhrase(),
                    "No authorized OAuth2 client was found for the current session",
                    "/api/v1/auth/token-info",
                    List.of("Log in again so Spring Security can store the authorized client")
            );
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }

        OidcUser oidcUser = authentication.getPrincipal() instanceof OidcUser principal ? principal : null;
        Instant accessTokenExpiresAt = authorizedClient.getAccessToken().getExpiresAt();

        OAuthTokenInfoResponse response = new OAuthTokenInfoResponse(
                true,
                authorizedClient.getClientRegistration().getRegistrationId(),
                authentication.getName(),
                authorizedClient.getAccessToken().getTokenType().getValue(),
                authorizedClient.getAccessToken().getIssuedAt(),
                accessTokenExpiresAt,
                secondsUntil(accessTokenExpiresAt),
                authorizedClient.getAccessToken().getScopes(),
                authorizedClient.getAccessToken().getTokenValue(),
                authorizedClient.getRefreshToken() != null,
                authorizedClient.getRefreshToken() != null ? authorizedClient.getRefreshToken().getIssuedAt() : null,
                authorizedClient.getRefreshToken() != null ? authorizedClient.getRefreshToken().getTokenValue() : null,
                oidcUser != null ? oidcUser.getIdToken().getIssuedAt() : null,
                oidcUser != null ? oidcUser.getIdToken().getExpiresAt() : null,
                oidcUser != null ? previewToken(oidcUser.getIdToken().getTokenValue()) : null,
                "Spring is storing these tokens against your logged-in session. In a token-based API, clients usually send the access token as a Bearer token and use the refresh token to obtain a new access token."
        );

        return ResponseEntity.ok(response);
    }


    @GetMapping("/jwt-info")
    public Map<String, Object> tokenInfo(
            Authentication authentication,
            @AuthenticationPrincipal Jwt jwt
    ) {

        return Map.of(
                "authentication", Map.of(
                        "type", authentication.getClass().getSimpleName(),
                        "name", authentication.getName(),
                        "authenticated", authentication.isAuthenticated(),
                        "authorities", authentication.getAuthorities()
                ),

                "token", Map.of(
                        "subject", jwt.getSubject(),
                        "issuer", jwt.getIssuer(),
                        "audience", jwt.getAudience(),
                        "issuedAt", jwt.getIssuedAt(),
                        "expiresAt", jwt.getExpiresAt(),
                        "tokenValuePreview",
                        jwt.getTokenValue().substring(0, 30) + "..."
                ),

                "claims", jwt.getClaims()
        );
    }


    @GetMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create("/api/v1/auth/logout"))
                .build();
    }

    private ResponseEntity<ApiErrorResponse> oauthDisabledResponse(String path) {
        ApiErrorResponse errorResponse = new ApiErrorResponse(
                LocalDateTime.now(),
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                "OAuth login is disabled for the current application profile",
                path,
                List.of("Start the application with the oauth profile enabled")
        );
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(errorResponse);
    }

    private Long secondsUntil(java.time.Instant expiresAt) {
        if (expiresAt == null) {
            return null;
        }
        return Duration.between(java.time.Instant.now(), expiresAt).getSeconds();
    }

    private String previewToken(String tokenValue) {
        if (tokenValue == null || tokenValue.isBlank()) {
            return null;
        }

        int previewLength = Math.min(16, tokenValue.length());
        return tokenValue.substring(0, previewLength) + "...";
    }
}
