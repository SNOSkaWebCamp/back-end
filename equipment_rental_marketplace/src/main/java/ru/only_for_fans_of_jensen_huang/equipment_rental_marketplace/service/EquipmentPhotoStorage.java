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
import java.io.FilterOutputStream;
import java.io.OutputStream;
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
    private static final int MAX_STORED_PHOTOS = 10_000;
    private static final Set<String> ALLOWED_FORMATS = Set.of("JPEG", "PNG", "WEBP");
    private static final String UNSUPPORTED_FORMAT_MESSAGE =
            "Поддерживаются только JPG, JPEG, PNG и WebP";

    private final Path directory;
    private final long maxStorageBytes;

    public EquipmentPhotoStorage(@Value("${app.equipment.photos-dir}") String directory,
            @Value("${app.equipment.photos-max-storage-bytes:1073741824}") long maxStorageBytes) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        if (maxStorageBytes <= 0) {
            throw new IllegalArgumentException("Photo storage budget must be positive");
        }
        this.maxStorageBytes = maxStorageBytes;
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
    public synchronized String save(MultipartFile image) {
        if (image.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Загрузите фотографию");
        }
        if (image.getSize() > MAX_IMAGE_BYTES) {
            throw new MaxUploadSizeExceededException(MAX_IMAGE_BYTES);
        }

        BufferedImage photo = readPhoto(image);
        Path target = directory.resolve(UUID.randomUUID() + ".png");

        boolean created = false;
        try {
            long remaining = remainingStorageBytes();
            try (var output = new BudgetOutputStream(Files.newOutputStream(
                    target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE), remaining)) {
                created = true;
                if (!ImageIO.write(photo, "png", output)) {
                    throw new IOException("PNG writer unavailable");
                }
            }
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        deletePhoto(target);
                    }
                }
            });
        } catch (IOException | RuntimeException ex) {
            if (created) {
                deletePhoto(target);
            }
            if (ex instanceof ResponseStatusException status) {
                throw status;
            }
            if (ex.getCause() instanceof ResponseStatusException status) {
                throw status;
            }
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Не удалось сохранить фотографию", ex);
        }
        return URL_PREFIX + target.getFileName();
    }

    private long remainingStorageBytes() throws IOException {
        long remaining = maxStorageBytes;
        int filesCount = 0;
        try (var files = Files.walk(directory)) {
            var regularFiles = files.filter(Files::isRegularFile).iterator();
            while (regularFiles.hasNext()) {
                long size = Files.size(regularFiles.next());
                if (size >= remaining || ++filesCount >= MAX_STORED_PHOTOS) {
                    throw storageFull();
                }
                remaining -= size;
            }
        }
        return remaining;
    }

    void discardAfterCommit(String url) {
        if (url == null || !url.startsWith(URL_PREFIX)) {
            return;
        }
        String filename = url.substring(URL_PREFIX.length());
        if (!filename.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.png")) {
            return;
        }
        Path target = directory.resolve(filename);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deletePhoto(target);
            }
        });
    }

    private synchronized void deletePhoto(Path photo) {
        try {
            Files.deleteIfExists(photo);
        } catch (IOException ex) {
            LOG.warn("Не удалось удалить файл фотографии: {}", photo, ex);
        }
    }

    private static ResponseStatusException storageFull() {
        return new ResponseStatusException(HttpStatus.INSUFFICIENT_STORAGE,
                "Превышен лимит хранилища фотографий");
    }

    private static final class BudgetOutputStream extends FilterOutputStream {
        private long remaining;

        BudgetOutputStream(OutputStream output, long remaining) {
            super(output);
            this.remaining = remaining;
        }

        @Override
        public void write(int value) throws IOException {
            if (remaining == 0) throw storageFull();
            out.write(value);
            remaining--;
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            if (length > remaining) throw storageFull();
            out.write(bytes, offset, length);
            remaining -= length;
        }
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