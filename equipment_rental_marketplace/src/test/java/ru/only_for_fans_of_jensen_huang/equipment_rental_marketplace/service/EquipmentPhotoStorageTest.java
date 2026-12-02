package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class EquipmentPhotoStorageTest {
    @TempDir Path directory;

    private MockMultipartFile photo() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", output);
        return new MockMultipartFile("image", "photo.png", "image/png", output.toByteArray());
    }

    @Test void retainedFilesConsumeBudgetAndFailedWriteLeavesNoFile() throws Exception {
        Files.write(directory.resolve("retained.png"), new byte[95]);
        var storage = new EquipmentPhotoStorage(directory.toString(), 100);
        TransactionSynchronizationManager.initSynchronization();
        try {
            var failure = assertThrows(ResponseStatusException.class, () -> storage.save(photo()));
            assertEquals(HttpStatus.INSUFFICIENT_STORAGE, failure.getStatusCode());
            try (var files = Files.list(directory)) {
                assertEquals(1, files.count());
            }
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test void rollbackReclaimsNewFile() throws Exception {
        var storage = new EquipmentPhotoStorage(directory.toString(), 10000);
        TransactionSynchronizationManager.initSynchronization();
        try {
            String url = storage.save(photo());
            Path saved = directory.resolve(url.substring(EquipmentPhotoStorage.URL_PREFIX.length()));
            assertTrue(Files.exists(saved));
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            assertFalse(Files.exists(saved));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test void previousPhotoIsDeletedOnlyAfterCommit() throws Exception {
        var storage = new EquipmentPhotoStorage(directory.toString(), 10000);
        String filename = java.util.UUID.randomUUID() + ".png";
        Path previous = Files.write(directory.resolve(filename), new byte[] {1});
        TransactionSynchronizationManager.initSynchronization();
        try {
            storage.discardAfterCommit(EquipmentPhotoStorage.URL_PREFIX + filename);
            assertTrue(Files.exists(previous));
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertFalse(Files.exists(previous));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
