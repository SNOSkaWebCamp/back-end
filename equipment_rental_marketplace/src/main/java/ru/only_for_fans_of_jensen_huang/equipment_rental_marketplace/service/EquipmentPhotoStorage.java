package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class EquipmentPhotoStorage {

    public static final String URL_PREFIX = "/api/equipment/photos/";

    private static final Logger LOG = LoggerFactory.getLogger(EquipmentPhotoStorage.class);
    private static final long MAX_PIXELS = 16_000_000L;

    private final Path directory;

    public EquipmentPhotoStorage(@Value("${app.equipment.photos-dir}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public Path directory() {
        return directory;
    }

    public String save(MultipartFile image) {
        if (image.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Загрузите фотографию");
        }

        BufferedImage photo = readPhoto(image);
        try {
            Files.createDirectories(directory);
            Path target = Files.createTempFile(directory, "photo-", ".png");

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status == STATUS_ROLLED_BACK) {
                                try {
                                    Files.deleteIfExists(target);
                                } catch (IOException ex) {
                                    LOG.warn("Не удалось удалить файл после отката: {}", target, ex);
                                }
                            }
                        }
                    });

            if (!ImageIO.write(photo, "png", target.toFile())) {
                throw new IOException("PNG writer unavailable");
            }
            return URL_PREFIX + target.getFileName();
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Не удалось сохранить фотографию", ex);
        }
    }

    private BufferedImage readPhoto(MultipartFile image) {
        try (var source = image.getInputStream();
             var input = new MemoryCacheImageInputStream(source)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Поддерживаются только JPEG и PNG");
            }

            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!"JPEG".equalsIgnoreCase(format) && !"PNG".equalsIgnoreCase(format)) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Поддерживаются только JPEG и PNG");
                }

                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Максимальное разрешение фото — 16 мегапикселей");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Не удалось прочитать фотографию", ex);
        }
    }
}