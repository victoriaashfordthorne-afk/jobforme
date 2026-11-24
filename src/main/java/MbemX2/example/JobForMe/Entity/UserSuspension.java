
package MbemX2.example.JobForMe.Entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_suspensions",
        indexes = {
                @Index(name = "idx_suspension_user", columnList = "user_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Records account suspensions and their reasons.")
public class UserSuspension {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique suspension record identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @Schema(description = "User whose account was suspended.")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false)
    @Schema(description = "Administrator who suspended the account.")
    private User admin;

    @Column(name = "reason", nullable = false, length = 1000)
    @Schema(description = "Reason for suspending the account.",
            example = "Repeated violation of platform rules.")
    private String reason;

    @Column(name = "suspended_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the account was suspended.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime suspendedAt;

    @Column(name = "suspension_ends_at")
    @Schema(description = "Scheduled end of the suspension. Null means indefinite.")
    private LocalDateTime suspensionEndsAt;

    @Column(name = "reactivated_at")
    @Schema(description = "Date and time when the account was reactivated.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime reactivatedAt;

    @Column(name = "active", nullable = false)
    @Schema(description = "Indicates whether this suspension is currently active.",
            example = "true")
    private Boolean active = true;

    @PrePersist
    protected void onCreate() {
        suspendedAt = LocalDateTime.now();
    }
    public static UserSuspension create(
            User user,
            User admin,
            String reason,
            LocalDateTime suspensionEndsAt) {

        if (user == null || admin == null) {
            throw new IllegalArgumentException(
                    "User and administrator are required."
            );
        }

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "A suspension reason is required."
            );
        }

        if (suspensionEndsAt != null
                && !suspensionEndsAt.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Suspension end must be in the future."
            );
        }

        UserSuspension suspension = new UserSuspension();
        suspension.user = user;
        suspension.admin = admin;
        suspension.reason = reason.trim();
        suspension.suspensionEndsAt = suspensionEndsAt;
        suspension.active = true;

        return suspension;
    }

    public void reactivate() {

        if (!Boolean.TRUE.equals(active)) {
            throw new IllegalStateException(
                    "This suspension is already inactive."
            );
        }

        active = false;
        reactivatedAt = LocalDateTime.now();
    }
}

