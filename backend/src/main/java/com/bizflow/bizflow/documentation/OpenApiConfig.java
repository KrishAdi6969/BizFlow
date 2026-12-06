package com.bizflow.bizflow.documentation;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger/OpenAPI setup (UI at /swagger-ui.html). Declares the two headers every protected
 * endpoint needs so they can be filled in once via "Authorize".
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI bizFlowOpenApi() {
        Info info = new Info().title("BizFlow API").version("v1");
        info.description("""
                Protected endpoints need `Authorization: Bearer <accessToken>` and `BUSINESS_ID: <businessId>` \
                (both returned by `POST /api/v1/auth/login`). Missing or invalid token: 401. \
                Role not allowed: 403. Roles are hierarchical: PLATFORM_ADMIN > BUSINESS_MANAGER > INVENTORY_MANAGER.""");
        var bearer = new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT");
        var business = new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.HEADER).name("BUSINESS_ID");
        Components components = new Components().addSecuritySchemes("bearerAuth", bearer);
        components.addSecuritySchemes("businessId", business);
        var required = new SecurityRequirement().addList("bearerAuth").addList("businessId");
        return new OpenAPI().info(info).components(components).addSecurityItem(required);
    }
}
