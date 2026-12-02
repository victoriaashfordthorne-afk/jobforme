
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.ProviderStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(
        name = "provider_profiles",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_provider_user",
                        columnNames = "user_id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Stores service-provider-specific information.")
public class ProviderProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(
            description = "Unique provider profile identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            unique = true
    )
    @Schema(description = "User who owns this provider profile.")
    private User user;

    @Column(nullable = false, length = 100)
    @Schema(
            description = "Neighborhood where the provider offers services.",
            example = "Bonamoussadi"
    )
    private String neighborhood;

    @ElementCollection
    @CollectionTable(
            name = "provider_skills",
            joinColumns = @JoinColumn(name = "provider_profile_id")
    )
    @Column(name = "skill", nullable = false, length = 100)
    @Schema(
            description = "List of services the provider can perform.",
            example = "[\"PLUMBING\", \"ELECTRICITY\"]"
    )
    private Set<String> skills = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_status", nullable = false, length = 20)
    @Schema(
            description = "Current activation status of the provider profile.",
            example = "INCOMPLETE",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private ProviderStatus providerStatus = ProviderStatus.INCOMPLETE;

    @Column(name = "credits_balance", nullable = false)
    @Schema(
            description = "Number of credits currently available.",
            example = "5",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private Integer creditsBalance = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(
            description = "Date and time the provider profile was created.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    @Schema(
            description = "Date and time the profile was last updated.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public static ProviderProfile create(
            User user,
            String neighborhood,
            Set<String> skills
    ) {
        if (user == null) {
            throw new IllegalArgumentException("User is required.");
        }

        ProviderProfile profile = new ProviderProfile();

        profile.user = user;
        profile.neighborhood = neighborhood;
        profile.skills = skills == null
                ? new HashSet<>()
                : new HashSet<>(skills);

        return profile;
    }

    public void deductCredits(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Credit deduction must be greater than zero."
            );
        }

        if (creditsBalance < amount) {
            throw new IllegalStateException(
                    "Insufficient credits to apply for this job."
            );
        }

        creditsBalance -= amount;
    }

    public void addCredits(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Credit addition must be greater than zero."
            );
        }

        creditsBalance += amount;
    }

    /**
     * Removes the full number of credits bought with a payment whose money has been refunded.
     * Unlike {@link #deductCredits(int)}, the balance may become negative: the provider then owes
     * those credits and cannot apply for jobs until the balance is restored.
     */
    public void reverseCreditsForRefund(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException(
                    "Credits to reverse must be greater than zero."
            );
        }

        creditsBalance -= amount;
    }

    public boolean hasNegativeBalance() {
        return creditsBalance != null && creditsBalance < 0;
    }

    public void adjustCredits(int amount) {
        if (amount == 0) {
            throw new IllegalArgumentException(
                    "Credit adjustment cannot be zero."
            );
        }

        if (amount > 0) {
            addCredits(amount);
        } else {
            deductCredits(Math.abs(amount));
        }
    }

    public void activate() {

        if (providerStatus == ProviderStatus.SUSPENDED) {
            throw new IllegalStateException(
                    "A suspended provider profile cannot be activated directly."
            );
        }

        if (user == null
                || user.getProfilePhoto() == null
                || user.getProfilePhoto().isBlank()) {
            throw new IllegalStateException(
                    "Upload a profile photo before activating your provider profile."
            );
        }

        if (neighborhood == null || neighborhood.isBlank()) {
            throw new IllegalStateException(
                    "Provide your neighborhood before activating your provider profile."
            );
        }

        if (skills == null || skills.isEmpty()) {
            throw new IllegalStateException(
                    "Select at least one skill before activating your provider profile."
            );
        }

        providerStatus = ProviderStatus.ACTIVE;
    }

    public void suspend() {
        if (providerStatus != ProviderStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Only active provider profiles can be suspended."
            );
        }

        providerStatus = ProviderStatus.SUSPENDED;
    }

    public void updateProfile(
            String neighborhood,
            Set<String> skills
    ) {
        if (neighborhood == null || neighborhood.isBlank()) {
            throw new IllegalArgumentException(
                    "Neighborhood is required."
            );
        }

        if (skills == null || skills.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one skill is required."
            );
        }

        this.neighborhood = neighborhood;
        this.skills = new HashSet<>(skills);
    }
}
