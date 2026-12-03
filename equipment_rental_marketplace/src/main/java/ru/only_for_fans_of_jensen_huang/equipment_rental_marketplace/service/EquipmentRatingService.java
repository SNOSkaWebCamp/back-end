package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class EquipmentRatingService {
    private final EntityManager entityManager;
    private final EquipmentService equipmentService;
    private final AuthService authService;

    public EquipmentRatingService(EntityManager entityManager, EquipmentService equipmentService, AuthService authService) {
        this.entityManager = entityManager;
        this.equipmentService = equipmentService;
        this.authService = authService;
    }

    public record Rating(Double ratingAverage, long ratingCount, Integer viewerRating, boolean canRate) {}

    @Transactional(readOnly = true)
    public Rating get(UUID equipmentId, String subject) {
        var equipment = equipmentService.requireActiveEquipment(equipmentId);
        var viewer = authService.requireUser(subject);
        return readRating(equipmentId, viewer.getId(), "renter".equals(viewer.getRole()),
                equipment.getRatingAverage(), equipment.getRatingCount());
    }

    @Transactional
    public Rating rate(UUID equipmentId, String subject, int score) {
        equipmentService.requireActiveEquipment(equipmentId);
        var viewer = authService.requireUser(subject);
        if (!"renter".equals(viewer.getRole()) || !hasRental(equipmentId, viewer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Оценить оборудование можно после начала аренды");
        }

        entityManager.createNativeQuery("""
                INSERT INTO equipment_ratings (equipment_id, renter_id, score)
                VALUES (:equipmentId, :renterId, :score)
                ON CONFLICT (equipment_id, renter_id) DO UPDATE SET score = EXCLUDED.score
                """)
                .setParameter("equipmentId", equipmentId)
                .setParameter("renterId", viewer.getId())
                .setParameter("score", score)
                .executeUpdate();

        var summary = (Object[]) entityManager.createNativeQuery("""
                SELECT avg(score), count(*) FROM equipment_ratings WHERE equipment_id = :equipmentId
                """)
                .setParameter("equipmentId", equipmentId)
                .getSingleResult();
        return new Rating(((Number) summary[0]).doubleValue(), ((Number) summary[1]).longValue(), score, true);
    }

    private Rating readRating(UUID equipmentId, long viewerId, boolean renter, Double average, long count) {
        if (!renter) {
            return new Rating(average, count, null, false);
        }
        Number viewerScore = (Number) entityManager.createNativeQuery("""
                SELECT score FROM equipment_ratings WHERE equipment_id = :equipmentId AND renter_id = :renterId
                """)
                .setParameter("equipmentId", equipmentId)
                .setParameter("renterId", viewerId)
                .getSingleResultOrNull();
        return new Rating(average, count, viewerScore == null ? null : viewerScore.intValue(),
                hasRental(equipmentId, viewerId));
    }

    private boolean hasRental(UUID equipmentId, long renterId) {
        return Boolean.TRUE.equals(entityManager.createNativeQuery("""
                SELECT EXISTS (
                    SELECT 1 FROM orders
                    WHERE equipment_id = :equipmentId AND renter_id = :renterId
                        AND status IN ('IN_RENT', 'COMPLETED', 'DISPUTED')
                )
                """)
                .setParameter("equipmentId", equipmentId)
                .setParameter("renterId", renterId)
                .getSingleResult());
    }
}
