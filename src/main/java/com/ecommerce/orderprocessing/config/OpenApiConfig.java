package com.ecommerce.orderprocessing.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Value("${app.security.oauth2.enabled:false}")
    private boolean oauthEnabled;

    @Value("${spring.security.oauth2.client.provider.keycloak.issuer-uri:}")
    private String issuerUri;

    @Bean
    public OpenAPI orderProcessingOpenApi() {
        OpenAPI openAPI = new OpenAPI()
                .info(new Info()
                        .title("Order Processing System API")
                        .description("REST API for placing orders and tracking order status.")
                        .version("v1")
                        .contact(new Contact().name("E-commerce Backend Team")));

        if (oauthEnabled && !issuerUri.isBlank()) {
            openAPI
                    .addSecurityItem(new SecurityRequirement().addList("keycloak"))
                    .components(new Components().addSecuritySchemes("keycloak", new SecurityScheme()
                            .type(SecurityScheme.Type.OPENIDCONNECT)
                            .openIdConnectUrl(issuerUri + "/.well-known/openid-configuration")));
        }

        return openAPI;
    }
}
