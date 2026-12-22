package pl.przemekdegorski.shop.inventory.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI inventoryServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Inventory service API")
                .version("v1")
                .description("Products with their price and available stock. Stock is reserved and "
                        + "released by the order saga."));
    }
}