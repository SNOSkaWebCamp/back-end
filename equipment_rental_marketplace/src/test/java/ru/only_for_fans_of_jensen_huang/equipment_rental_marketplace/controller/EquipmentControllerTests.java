package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.dto.UpdateEquipmentRequest;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.EquipmentService;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EquipmentControllerTests {
    private final EquipmentService service = mock(EquipmentService.class);
    private final UUID id = UUID.randomUUID();
    private final String path = "/api/equipment/" + id;
    private final MockMvc mvc =
            MockMvcBuilders.standaloneSetup(new EquipmentController(service)).build();

    @Test
    void putBindsMultipartFieldsWithOptionalPhoto() throws Exception {
        var image = new MockMultipartFile("image", "equipment.png", "image/png", new byte[]{1});
        var first = new MockMultipartFile("additionalPhotos", "front.png", "image/png", new byte[]{2});
        var second = new MockMultipartFile("additionalPhotos", "side.png", "image/png", new byte[]{3});
        for (var photo : new MockMultipartFile[]{null, image}) {
            var request = multipart(HttpMethod.PUT, path)
                    .file(first)
                    .file(second)
                    .param("title", "Projector")
                    .param("description", "Portable projector")
                    .param("pricePerDay", "50.25")
                    .param("category", "STAGE_PROJECTION");
            if (photo != null) {
                request.file(photo);
            }

            mvc.perform(request).andExpect(status().isOk());

            verify(service).updateEquipment(id, new UpdateEquipmentRequest(
                    "Projector", "Portable projector", new BigDecimal("50.25"), "STAGE_PROJECTION",
                    photo, List.of(first, second)));
        }
    }

    @Test
    void putRejectsMissingRequiredFields() throws Exception {
        mvc.perform(multipart(HttpMethod.PUT, path)).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        mvc.perform(delete(path)).andExpect(status().isNoContent());

        verify(service).deleteEquipment(id);
    }
}
