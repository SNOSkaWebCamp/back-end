package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.Formula;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "equipment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class Equipment {
    @Formula("(select avg(r.score) from equipment_ratings r where r.equipment_id = id)")
    private Double ratingAverage;

    @Formula("(select count(*) from equipment_ratings r where r.equipment_id = id)")
    private long ratingCount;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JoinColumn(name = "user_id", nullable = false)
    @ManyToOne(optional = false)
    private User owner;

    @Column(nullable = false)
    private String title;
    @Column(nullable = false)
    private String description;
    @Column(nullable = false)
    private BigDecimal pricePerDay;
    @Column(nullable = false)
    private String category;
    @Column(nullable = false)
    private String imageUrl;

    @ElementCollection
    @CollectionTable(name = "equipment_additional_photos", joinColumns = @JoinColumn(name = "equipment_id"))
    @OrderColumn(name = "position", nullable = false)
    @Column(name = "image_url", nullable = false)
    @BatchSize(size = 32)
    private List<String> additionalPhotoUrls = new ArrayList<>();

    public Equipment(User owner, String title, String description, BigDecimal pricePerDay, String category, String imageUrl) {
        this.owner = owner;
        updateDetails(title, description, pricePerDay, category, imageUrl);
        this.status = EquipmentStatus.ACTIVE;
        this.createdAt = Instant.now();
    }

    public void updateDetails(String title, String description, BigDecimal pricePerDay, String category, String imageUrl) {
        this.title = title;
        this.description = description;
        this.pricePerDay = pricePerDay;
        this.category = category;
        this.imageUrl = imageUrl;
    }

    public void deactivate() {
        this.status = EquipmentStatus.INACTIVE;
    }

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private EquipmentStatus status;
    @Column(nullable = false)
    private Instant createdAt;

}
