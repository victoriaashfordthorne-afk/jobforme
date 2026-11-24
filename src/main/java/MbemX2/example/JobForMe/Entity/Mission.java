
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.MissionStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "missions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Represents an agreed job between a customer and a service provider.")
public class Mission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(
            description = "Unique mission identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "application_id",
            nullable = false,
            unique = true
    )
    @Schema(description = "Accepted job application associated with this mission.")
    private JobApplication application;

    @Enumerated(EnumType.STRING)
    @Column(name = "mission_status", nullable = false, length = 30)
    @Schema(
            description = "Current status of the mission.",
            example = "AGREED"
    )
    private MissionStatus missionStatus = MissionStatus.AGREED;

    @Column(name = "started_at")
    @Schema(
            description = "Date and time when the work started.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    @Schema(
            description = "Date and time when both parties confirmed completion.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime completedAt;

    @Column(name = "customer_confirmed_completion", nullable = false)
    @Schema(description = "Whether the customer has confirmed mission completion.")
    private boolean customerConfirmedCompletion = false;

    @Column(name = "provider_confirmed_completion", nullable = false)
    @Schema(description = "Whether the provider has confirmed mission completion.")
    private boolean providerConfirmedCompletion = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancellation_requested_by")
    @Schema(description = "User who requested mission cancellation.")
    private User cancellationRequestedBy;

    @Column(name = "cancellation_reason", length = 500)
    @Schema(description = "Reason provided for requesting cancellation.")
    private String cancellationReason;

    @Column(name = "cancellation_response", length = 500)
    @Schema(description = "Response to the cancellation request.")
    private String cancellationResponse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancellation_reviewed_by")
    @Schema(description = "User who reviewed the cancellation request.")
    private User cancellationReviewedBy;

    @Column(name = "cancellation_reviewed_at")
    @Schema(description = "Date and time the cancellation request was reviewed.")
    private LocalDateTime cancellationReviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(
            description = "Date and time when the mission was created.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    @Schema(
            description = "Date and time when the mission was last updated.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime updatedAt;

    /**
     * Creates a mission from an accepted job application.
     */
    public static Mission create(JobApplication application) {

        Mission mission = new Mission();

        mission.application = application;
        mission.missionStatus = MissionStatus.AGREED;

        return mission;
    }


    /**
     * Starts the mission.
     */
    public void start() {

        if (missionStatus != MissionStatus.AGREED) {
            throw new IllegalStateException(
                    "Only an agreed mission can be started."
            );
        }

        this.missionStatus = MissionStatus.IN_PROGRESS;
        this.startedAt = LocalDateTime.now();
    }

    /**
     * Allows the customer or provider to request mission cancellation.
     */
    public void requestCancellation(User requester, String reason) {

        if (missionStatus != MissionStatus.AGREED
                && missionStatus != MissionStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Cancellation can only be requested for an agreed or ongoing mission."
            );
        }

        if (requester == null) {
            throw new IllegalArgumentException(
                    "The cancellation requester cannot be null."
            );
        }

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "A cancellation reason is required."
            );
        }

        Long requesterId = requester.getId();

        Long customerId = application.getJob()
                .getCustomer()
                .getId();

        Long providerId = application.getProviderProfile()
                .getUser()
                .getId();

        if (!requesterId.equals(customerId)
                && !requesterId.equals(providerId)) {
            throw new IllegalArgumentException(
                    "Only the customer or assigned provider can request cancellation."
            );
        }

        this.cancellationRequestedBy = requester;
        this.cancellationReason = reason.trim();
        this.missionStatus = MissionStatus.CANCELLATION_PENDING;
    }
    /**
     * Allows the other participant to approve or reject a cancellation request.
     */
    public void reviewCancellation(User reviewer, boolean approved, String response) {

        if (missionStatus != MissionStatus.CANCELLATION_PENDING) {
            throw new IllegalStateException(
                    "There is no pending cancellation request to review."
            );
        }

        if (reviewer == null) {
            throw new IllegalArgumentException(
                    "The reviewer cannot be null."
            );
        }

        Long reviewerId = reviewer.getId();

        Long customerId = application.getJob()
                .getCustomer()
                .getId();

        Long providerId = application.getProviderProfile()
                .getUser()
                .getId();

        Long requesterId = cancellationRequestedBy.getId();

        boolean isCustomer = reviewerId.equals(customerId);
        boolean isProvider = reviewerId.equals(providerId);

        if (!isCustomer && !isProvider) {
            throw new IllegalArgumentException(
                    "Only the customer or assigned provider can review cancellation."
            );
        }

        if (reviewerId.equals(requesterId)) {
            throw new IllegalArgumentException(
                    "The requester cannot review their own cancellation request."
            );
        }

        this.cancellationReviewedBy = reviewer;
        this.cancellationResponse = response;
        this.cancellationReviewedAt = LocalDateTime.now();

        if (approved) {
            this.missionStatus = MissionStatus.CANCELLED;
        } else {
            this.missionStatus = startedAt != null
                    ? MissionStatus.IN_PROGRESS
                    : MissionStatus.AGREED;
        }
    }

    /**
     * Allows the customer or provider to confirm mission completion.
     * The mission is completed only after both parties confirm.
     */
    public void confirmCompletion(User confirmer) {

        if (missionStatus != MissionStatus.IN_PROGRESS
                && missionStatus != MissionStatus.COMPLETION_PENDING) {
            throw new IllegalStateException(
                    "Only an ongoing mission can be marked as completed."
            );
        }

        if (confirmer == null) {
            throw new IllegalArgumentException(
                    "The confirmer cannot be null."
            );
        }

        Long confirmerId = confirmer.getId();

        Long customerId = application.getJob()
                .getCustomer()
                .getId();

        Long providerId = application.getProviderProfile()
                .getUser()
                .getId();

        if (confirmerId.equals(customerId)) {

            if (customerConfirmedCompletion) {
                throw new IllegalStateException(
                        "The customer has already confirmed completion."
                );
            }

            this.customerConfirmedCompletion = true;

        } else if (confirmerId.equals(providerId)) {

            if (providerConfirmedCompletion) {
                throw new IllegalStateException(
                        "The provider has already confirmed completion."
                );
            }

            this.providerConfirmedCompletion = true;

        } else {
            throw new IllegalArgumentException(
                    "Only the customer or assigned provider can confirm completion."
            );
        }

        if (customerConfirmedCompletion && providerConfirmedCompletion) {

            this.missionStatus = MissionStatus.COMPLETED;
            this.completedAt = LocalDateTime.now();

        } else {

            this.missionStatus = MissionStatus.COMPLETION_PENDING;
        }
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
