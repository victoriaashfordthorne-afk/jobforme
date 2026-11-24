
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.JobStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "jobs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Represents a job published by a customer.")
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique job identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    @Schema(description = "Customer who published the job.")
    private User customer;

    @Column(nullable = false, length = 50)
    @Schema(description = "Title of the job.",
            example = "Repair a leaking kitchen pipe")
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    @Schema(description = "Detailed description of the required work.",
            example = "I need a plumber to repair a leaking pipe in my kitchen.")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Schema(description = "Category of the job.",
            example = "PLUMBING")
    private JobCategory category;

    @Column(nullable = false, length = 100)
    @Schema(description = "Neighborhood where the work is required.",
            example = "Bonamoussadi")
    private String neighborhood;

    @Column(name = "desired_date")
    @Schema(description = "Date when the customer wants the work done.",
            example = "2026-12-01")
    private LocalDate desiredDate;

    @Column(nullable = false, precision = 12, scale = 2)
    @Schema(description = "Budget offered for the job.",
            example = "50000.00")
    private BigDecimal budget;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Schema(description = "Current status of the job.",
            example = "ACTIVE")
    private JobStatus status = JobStatus.ACTIVE;

    @OneToMany(
            mappedBy = "job",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @Schema(description = "Photos uploaded for this job.")
    private List<JobPhoto> photos = new ArrayList<>();

    @Column(name = "expires_at", nullable = false)
    @Schema(description = "Date and time when the job expires.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the job was published.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    @Schema(description = "Date and time when the job was last updated.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime updatedAt;

    public static Job create(
            User customer,
            String title,
            String description,
            JobCategory category,
            String neighborhood,
            LocalDate desiredDate,
            BigDecimal budget) {

        Job job = new Job();

        job.customer = customer;
        job.title = title;
        job.description = description;
        job.category = category;
        job.neighborhood = neighborhood;
        job.desiredDate = desiredDate;
        job.budget = budget;

        return job;
    }


    public void suspend() {

        if (status != JobStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Only active jobs can be suspended."
            );
        }

        this.status = JobStatus.SUSPENDED;
    }

    public void reactivate() {

        if (status != JobStatus.SUSPENDED) {
            throw new IllegalStateException(
                    "Only suspended jobs can be reactivated."
            );
        }

        if (expiresAt != null && !expiresAt.isAfter(LocalDateTime.now())) {
            this.status = JobStatus.EXPIRED;

            throw new IllegalStateException(
                    "This job has expired and cannot be reactivated."
            );
        }

        this.status = JobStatus.ACTIVE;
    }

    public void updateDetails(
            String title,
            String description,
            JobCategory category,
            String neighborhood,
            LocalDate desiredDate,
            BigDecimal budget) {

        if (status != JobStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Only active jobs can be updated."
            );
        }

        this.title = title;
        this.description = description;
        this.category = category;
        this.neighborhood = neighborhood;
        this.desiredDate = desiredDate;
        this.budget = budget;
    }

    public void delete() {
        if (status == JobStatus.DELETED) {
            throw new IllegalStateException("Job is already deleted.");
        }

        this.status = JobStatus.DELETED;
    }

    public void markAsFilled() {
        if (this.status != JobStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Only active jobs can be marked as filled."
            );
        }

        this.status = JobStatus.FILLED;
    }
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        expiresAt = createdAt.plusDays(30);
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
