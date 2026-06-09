package com.ecommerce.orderprocessing.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.core.user.OAuth2UserAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
public class SecurityConfig {

    private static final String[] PUBLIC_ENDPOINTS = {
            "/",
            "/error",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/api-docs/**",
            "/v3/api-docs/**",
            "/api/v1/auth/**",
            "/actuator/health",
            "/actuator/health/**",
            "/login/**",
            "/oauth2/**"
    };

    @Bean
    @ConditionalOnProperty(name = "app.security.oauth2.enabled", havingValue = "false", matchIfMissing = true)
    public SecurityFilterChain openSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.security.oauth2.enabled", havingValue = "true")
    public SecurityFilterChain oauth2SecurityFilterChain(
            HttpSecurity http,
            ClientRegistrationRepository clientRegistrationRepository,
            @Value("${app.security.oauth2.post-logout-redirect-uri:{baseUrl}/swagger-ui.html}")
            String postLogoutRedirectUri
    ) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2Login(Customizer.withDefaults())
                .oauth2Client(Customizer.withDefaults())
                .oauth2ResourceServer(oauth ->
                    oauth.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(
                                jwtAuthenticationConverter()
                        )
                    )
            )
                .logout(logout -> logout
                        .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults()
                                .matcher(HttpMethod.GET, "/api/v1/auth/logout"))
                        .logoutSuccessHandler(oidcLogoutSuccessHandler(
                                clientRegistrationRepository,
                                postLogoutRedirectUri
                        ))
                );

        return http.build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.security.oauth2.enabled", havingValue = "true")
    public GrantedAuthoritiesMapper userAuthoritiesMapper() {
        return authorities -> {
            Set<GrantedAuthority> mappedAuthorities = new LinkedHashSet<>();
            authorities.forEach(authority -> {
                mappedAuthorities.add(authority);

                if (authority instanceof OidcUserAuthority oidcUserAuthority) {
                    if (oidcUserAuthority.getUserInfo() != null) {
                        mappedAuthorities.addAll(extractKeycloakAuthorities(oidcUserAuthority.getUserInfo().getClaims()));
                    }
                    mappedAuthorities.addAll(extractKeycloakAuthorities(oidcUserAuthority.getIdToken().getClaims()));
                }

                if (authority instanceof OAuth2UserAuthority oauth2UserAuthority) {
                    mappedAuthorities.addAll(extractKeycloakAuthorities(oauth2UserAuthority.getAttributes()));
                }
            });
            return mappedAuthorities;
        };
    }

    @Bean
    @SuppressWarnings("unchecked")
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Set<GrantedAuthority> authorities = new LinkedHashSet<>();
            Map<String, Object> realmAccess = jwt.getClaim("realm_access");

            if (realmAccess != null) {
                Collection<String> roles = (Collection<String>) realmAccess.get("roles");

                if (roles != null) {
                    roles.forEach(role ->
                            authorities.add(
                                    new SimpleGrantedAuthority(
                                            "ROLE_" + role.toUpperCase()
                                    )
                            ));
                }
            }

            return authorities;
        });

        return converter;
    }

    private LogoutSuccessHandler oidcLogoutSuccessHandler(
            ClientRegistrationRepository clientRegistrationRepository,
            String postLogoutRedirectUri
    ) {
        OidcClientInitiatedLogoutSuccessHandler logoutSuccessHandler =
                new OidcClientInitiatedLogoutSuccessHandler(clientRegistrationRepository);
        logoutSuccessHandler.setPostLogoutRedirectUri(postLogoutRedirectUri);
        return logoutSuccessHandler;
    }

    private Collection<GrantedAuthority> extractKeycloakAuthorities(Map<String, Object> claims) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        authorities.addAll(toAuthorities(asStringCollection(claims.get("groups")), "GROUP_"));

        Object realmAccess = claims.get("realm_access");
        if (realmAccess instanceof Map<?, ?> realmAccessMap) {
            authorities.addAll(toAuthorities(asStringCollection(realmAccessMap.get("roles")), "ROLE_"));
        }

        Object resourceAccess = claims.get("resource_access");
        if (resourceAccess instanceof Map<?, ?> resourceAccessMap) {
            resourceAccessMap.forEach((clientId, value) -> {
                if (value instanceof Map<?, ?> clientAccess) {
                    authorities.addAll(toAuthorities(
                            asStringCollection(clientAccess.get("roles")),
                            "ROLE_" + clientId + "_"
                    ));
                }
            });
        }

        return authorities;
    }

    private Collection<String> asStringCollection(Object value) {
        if (!(value instanceof Collection<?> collection)) {
            return java.util.List.of();
        }

        java.util.List<String> values = new ArrayList<>();
        for (Object entry : collection) {
            if (entry != null) {
                values.add(entry.toString());
            }
        }
        return values;
    }

    private Collection<GrantedAuthority> toAuthorities(Collection<String> values, String prefix) {
        return values.stream()
                .map(value -> (GrantedAuthority) new SimpleGrantedAuthority(
                        prefix + value.toUpperCase().replace('-', '_')
                ))
                .toList();
    }
}
