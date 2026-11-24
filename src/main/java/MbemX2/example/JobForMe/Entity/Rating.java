
package MbemX2.example.JobForMe.Entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "ratings",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_rating_mission_reviewer",
                        columnNames = {"mission_id", "reviewer_id"}
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Represents a rating submitted by a customer or service provider after a mission.")
public class Rating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique rating identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mission_id", nullable = false)
    @Schema(description = "Mission being rated.")
    private Mission mission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id", nullable = false)
    @Schema(description = "User who submitted the rating.")
    private User reviewer;

    @Column(nullable = false)
    @Schema(description = "Rating score between 1 and 5.",
            example = "5",
            minimum = "1",
            maximum = "5",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer score;

    @Column(length = 500)
    @Schema(description = "Optional written feedback.",
            example = "Excellent service. The work was completed on time.")
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the rating was submitted.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;


    /**
     * Creates a rating for a completed mission.
     */
    public static Rating create(
            Mission mission,
            User reviewer,
            Integer score,
            String comment
    ) {

        if (score == null || score < 1 || score > 5) {
            throw new IllegalArgumentException(
                    "Rating score must be between 1 and 5."
            );
        }

        Rating rating = new Rating();

        rating.mission = mission;
        rating.reviewer = reviewer;
        rating.score = score;
        rating.comment = comment != null ? comment.trim() : null;

        return rating;
    }
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

