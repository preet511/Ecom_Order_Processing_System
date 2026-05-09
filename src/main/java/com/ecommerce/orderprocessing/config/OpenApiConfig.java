package com.ecommerce.orderprocessing.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI orderProcessingOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Order Processing System API")
                        .description("REST API for placing orders and tracking order status.")
                        .version("v1")
                        .contact(new Contact().name("E-commerce Backend Team")));
    }
}
