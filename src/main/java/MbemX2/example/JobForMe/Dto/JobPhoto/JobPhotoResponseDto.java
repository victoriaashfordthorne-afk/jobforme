package MbemX2.example.JobForMe.Dto.JobPhoto;


import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing information about a job photo.")
public record JobPhotoResponseDto(

        @Schema(description = "Unique identifier of the job photo.")
        Long id,

        @Schema(description = "URL of the uploaded photo.")
        String imageUrl,

        @Schema(description = "Date and time when the photo was uploaded.")
        LocalDateTime createdAt

) {
}
