
package MbemX2.example.JobForMe.Entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "credit_packages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Represents a credit package available for purchase by service providers.")
public class CreditPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique credit package identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @Column(nullable = false, length = 100)
    @Schema(description = "Name of the credit package.",
            example = "Starter Package")
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    @Schema(description = "Description of the credit package.",
            example = "A package containing 5 application credits.")
    private String description;

    @Column(name = "credit_quantity", nullable = false)
    @Schema(description = "Number of credits included in the package.",
            example = "5")
    private Integer creditQuantity;

    @Column(nullable = false, precision = 12, scale = 2)
    @Schema(description = "Package price in XAF.",
            example = "1000.00")
    private BigDecimal price;

    @Column(name = "active", nullable = false)
    @Schema(description = "Indicates whether the package is available for purchase.",
            example = "true")
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the package was created.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    @Schema(description = "Date and time when the package was last updated.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime updatedAt;


    /**
     * Creates a new credit package.
     */
    public static CreditPackage create(
            String name,
            String description,
            Integer creditQuantity,
            BigDecimal price
    ) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Package name is required.");
        }

        requireDescription(description);

        if (creditQuantity == null || creditQuantity <= 0) {
            throw new IllegalArgumentException(
                    "Credit quantity must be greater than zero."
            );
        }

        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Package price must be greater than zero."
            );
        }

        CreditPackage creditPackage = new CreditPackage();

        creditPackage.name = name.trim();
        creditPackage.description = description.trim();
        creditPackage.creditQuantity = creditQuantity;
        creditPackage.price = price;
        creditPackage.active = true;

        return creditPackage;
    }

    /**
     * Updates the credit package information.
     */
    public void update(
            String name,
            String description,
            Integer creditQuantity,
            BigDecimal price,
            Boolean active
    ) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Package name is required.");
        }

        requireDescription(description);

        if (creditQuantity == null || creditQuantity <= 0) {
            throw new IllegalArgumentException(
                    "Credit quantity must be greater than zero."
            );
        }

        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Package price must be greater than zero."
            );
        }

        this.name = name.trim();
        this.description = description.trim();
        this.creditQuantity = creditQuantity;
        this.price = price;
        this.active = active != null ? active : this.active;
    }

    // The description column is NOT NULL, so a missing or blank description is rejected here
    // as well as in the request DTO.
    private static void requireDescription(String description) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Package description is required.");
        }
    }

    /**
     * Deactivates the credit package.
     */
    public void deactivate() {
        this.active = false;
    }

    /**
     * Activates the credit package.
     */
    public void activate() {
        this.active = true;
    }
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

