package com.fitnessclub.fitnessclubbackend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Fitness Club API")
                        .version("1.0")
                        .description("Система учёта для фитнес-клуба: пользователи и роли, абонементы, расписание "
                                + "групповых занятий и запись на них. Вход через кнопку Authorize (HTTP Basic: "
                                + "email и пароль). Какие методы доступны, зависит от роли: ADMIN, MANAGER, TRAINER, CUSTOMER."))
                .addSecurityItem(new SecurityRequirement().addList("basicAuth"))
                .components(new Components()
                        .addSecuritySchemes("basicAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("basic")));
    }

    /**
     * Ответы 401 и 403 одинаковы для всех методов
     */
    @Bean
    public OpenApiCustomizer commonResponsesCustomizer() {
        return openApi -> openApi.getPaths().values().forEach(pathItem ->
                pathItem.readOperations().forEach(operation -> {
                    ApiResponses responses = operation.getResponses();
                    responses.putIfAbsent("401", new ApiResponse()
                            .description("Не указан логин и пароль или они неверные"));
                    responses.putIfAbsent("403", new ApiResponse()
                            .description("Недостаточно прав: роль пользователя не допускает этот метод"));
                }));
    }
}