package com.ecommerce.orderprocessing.dto.response;

import java.util.List;

public record AuthenticatedUserResponse(
        boolean authenticated,
        String principalName,
        String username,
        String fullName,
        String email,
        String issuer,
        String subject,
        List<String> authorities
) {

    public static AuthenticatedUserResponse anonymous() {
        return new AuthenticatedUserResponse(false, null, null, null, null, null, null, List.of());
    }
}
