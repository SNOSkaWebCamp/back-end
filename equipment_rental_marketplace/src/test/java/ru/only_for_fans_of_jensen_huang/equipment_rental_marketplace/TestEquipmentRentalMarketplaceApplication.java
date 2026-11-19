package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace;

import org.springframework.boot.SpringApplication;

public class TestEquipmentRentalMarketplaceApplication {

    public static void main(String[] args) {
        SpringApplication.from(EquipmentRentalMarketplaceApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
