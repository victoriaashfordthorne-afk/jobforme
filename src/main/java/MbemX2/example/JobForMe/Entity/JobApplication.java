
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.ApplicationStatus;
import MbemX2.example.JobForMe.enums.JobStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "job_applications",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_job_provider_application",
                        columnNames = {"job_id", "provider_profile_id"}
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Represents a service provider's application for a job.")
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique application identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    @Schema(description = "Job for which the provider is applying.")
    private Job job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_profile_id", nullable = false)
    @Schema(description = "Provider profile submitting the application.")
    private ProviderProfile providerProfile;

    @Column(length = 200)
    @Schema(description = "Optional message from the service provider.",
            example = "I have experience repairing kitchen pipes.",
            maxLength = 200)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Schema(description = "Current status of the application.",
            example = "PENDING",
            accessMode = Schema.AccessMode.READ_ONLY)
    private ApplicationStatus status = ApplicationStatus.PENDING;

    @Column(name = "credits_spent", nullable = false)
    @Schema(description = "Number of credits charged for this application.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Integer creditsSpent;

    @Column(name = "applied_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the application was submitted.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime appliedAt;

    @Column(name = "updated_at")
    @Schema(description = "Date and time when the application was last updated.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime updatedAt;

    /**
     * Creates a new application for a job.
     */
    public static JobApplication create(
            Job job,
            ProviderProfile providerProfile,
            String message,
            Integer creditsSpent) {

        JobApplication application = new JobApplication();

        application.job = job;
        application.providerProfile = providerProfile;
        application.message = message;
        application.creditsSpent = creditsSpent;

        return application;
    }


    public void accept() {
        if (status != ApplicationStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending applications can be accepted."
            );
        }

        this.status = ApplicationStatus.ACCEPTED;
    }

    public void reject() {
        if (status != ApplicationStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending applications can be rejected."
            );
        }

        this.status = ApplicationStatus.REJECTED;
    }

    public void withdraw() {
        if (status != ApplicationStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending applications can be withdrawn."
            );
        }

        this.status = ApplicationStatus.WITHDRAWN;
    }

    public void close() {
        if (status == ApplicationStatus.PENDING) {
            this.status = ApplicationStatus.CLOSED;
        }
    }




    @PrePersist
    protected void onCreate() {
        appliedAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }


}

