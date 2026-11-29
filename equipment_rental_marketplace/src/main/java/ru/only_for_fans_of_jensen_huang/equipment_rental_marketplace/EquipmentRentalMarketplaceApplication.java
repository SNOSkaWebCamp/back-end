package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(
        title = "Маркетплейс аренды оборудования",
        description = "Регистрация, подтверждение электронной почты, вход и просмотр своего профиля.",
        version = "v0"))
public class EquipmentRentalMarketplaceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EquipmentRentalMarketplaceApplication.class, args);
    }

}
