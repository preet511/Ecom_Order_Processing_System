package com.ecommerce.orderprocessing.dto.response;

import java.time.Instant;
import java.util.Set;

public record OAuthTokenInfoResponse(
        boolean authenticated,
        String clientRegistrationId,
        String principalName,
        String accessTokenType,
        Instant accessTokenIssuedAt,
        Instant accessTokenExpiresAt,
        Long accessTokenExpiresInSeconds,
        Set<String> accessTokenScopes,
        String accessTokenPreview,
        boolean refreshTokenAvailable,
        Instant refreshTokenIssuedAt,
        String refreshTokenPreview,
        Instant idTokenIssuedAt,
        Instant idTokenExpiresAt,
        String idTokenPreview,
        String note
) {
}
