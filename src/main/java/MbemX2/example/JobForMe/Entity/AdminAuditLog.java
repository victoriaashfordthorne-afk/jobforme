
package MbemX2.example.JobForMe.Entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "admin_audit_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Records important actions performed by administrators.")
public class AdminAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique audit log identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false)
    @Schema(description = "Administrator who performed the action.")
    private User admin;

    @Column(name = "action", nullable = false, length = 100)
    @Schema(description = "Action performed by the administrator.",
            example = "SUSPEND_USER")
    private String action;

    @Column(name = "target_type", nullable = false, length = 50)
    @Schema(description = "Type of resource affected by the action.",
            example = "USER")
    private String targetType;

    @Column(name = "target_id")
    @Schema(description = "Identifier of the affected resource.",
            example = "25")
    private Long targetId;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    @Schema(description = "Detailed explanation of the administrator's action.",
            example = "Suspended a user for violating platform rules.")
    private String description;

    @Column(name = "ip_address", length = 45)
    @Schema(description = "IP address from which the action was performed.",
            example = "192.168.1.10")
    private String ipAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the action was recorded.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
    public static AdminAuditLog create(
            User admin,
            String action,
            String targetType,
            Long targetId,
            String description,
            String ipAddress) {

        if (admin == null) {
            throw new IllegalArgumentException(
                    "Administrator is required."
            );
        }

        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException(
                    "Action is required."
            );
        }

        if (targetType == null || targetType.isBlank()) {
            throw new IllegalArgumentException(
                    "Target type is required."
            );
        }

        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException(
                    "Description is required."
            );
        }

        AdminAuditLog log = new AdminAuditLog();

        log.admin = admin;
        log.action = action.trim();
        log.targetType = targetType.trim();
        log.targetId = targetId;
        log.description = description.trim();
        log.ipAddress = ipAddress;

        return log;
    }
}

