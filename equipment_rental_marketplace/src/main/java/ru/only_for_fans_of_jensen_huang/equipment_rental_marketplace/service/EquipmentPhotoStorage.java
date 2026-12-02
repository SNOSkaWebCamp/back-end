package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;


@Component
public class EquipmentPhotoStorage {

    public static final String URL_PREFIX = "/uploads/equipment/";

    private static final Logger LOG = LoggerFactory.getLogger(EquipmentPhotoStorage.class);
    private static final long MAX_PIXELS = 16_000_000L;
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_FORMATS = Set.of("JPEG", "PNG", "WEBP");
    private static final String UNSUPPORTED_FORMAT_MESSAGE =
            "Поддерживаются только JPG, JPEG, PNG и WebP";

    private final Path directory;

    public EquipmentPhotoStorage(@Value("${app.equipment.photos-dir}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    @PostConstruct
    void initializeDirectory() {
        try {
            Files.createDirectories(directory);
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Не удалось создать каталог фотографий: " + directory, ex);
        }
    }

    public Path directory() {
        return directory;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String save(MultipartFile image) {
        if (image.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Загрузите фотографию");
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new MaxUploadSizeExceededException(MAX_IMAGE_BYTES);
        }

        BufferedImage photo = readPhoto(image);
        Path target = directory.resolve(UUID.randomUUID() + ".png");

        try (var output = Files.newOutputStream(
                target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {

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

            if (!ImageIO.write(photo, "png", output)) {
                throw new IOException("PNG writer unavailable");
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Не удалось сохранить фотографию", ex);
        }

        return URL_PREFIX + target.getFileName();
    }

    private BufferedImage readPhoto(MultipartFile image) {
        try (var source = image.getInputStream();
             var input = new MemoryCacheImageInputStream(source)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, UNSUPPORTED_FORMAT_MESSAGE);
            }

            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toUpperCase(Locale.ROOT);
                if (!ALLOWED_FORMATS.contains(format)) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, UNSUPPORTED_FORMAT_MESSAGE);
                }

                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Максимальное разрешение фото — 16 мегапикселей");
                }

                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Фотография повреждена или не читается", ex);
        }
    }
}