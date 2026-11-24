package MbemX2.example.JobForMe.Entity;




import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "job_photos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Stores photos uploaded for a published job.")
public class JobPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique identifier of the job photo.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @Column(name = "image_url", nullable = false, length = 1000)
    @Schema(description = "Secure Cloudinary URL of the uploaded job photo.",
            example = "https://res.cloudinary.com/demo/image/upload/job-photo.jpg")
    private String imageUrl;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    @Schema(description = "Job associated with this photo.")
    private Job job;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the photo was added.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

