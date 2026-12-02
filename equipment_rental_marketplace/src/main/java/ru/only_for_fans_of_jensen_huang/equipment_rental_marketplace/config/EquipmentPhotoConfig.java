package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.config;

import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.EquipmentPhotoStorage;

@Configuration
public class EquipmentPhotoConfig implements WebMvcConfigurer {

    private final EquipmentPhotoStorage photoStorage;

    public EquipmentPhotoConfig(EquipmentPhotoStorage photoStorage) {
        this.photoStorage = photoStorage;
    }

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        String location = photoStorage.directory().toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }

        registry.addResourceHandler(EquipmentPhotoStorage.URL_PREFIX + "**")
                .addResourceLocations(location);
    }
}
