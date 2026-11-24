package MbemX2.example.JobForMe.Dto.Common;



import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Standard paginated API response.")
public record PageResponseDto<T>(

        @Schema(description = "Records returned on the current page.")
        List<T> content,

        @Schema(description = "Current page number, starting from zero.", example = "0")
        int pageNumber,

        @Schema(description = "Number of records requested per page.", example = "10")
        int pageSize,

        @Schema(description = "Total number of records available.", example = "125")
        long totalElements,

        @Schema(description = "Total number of available pages.", example = "13")
        int totalPages,

        @Schema(description = "Indicates whether another page exists.", example = "true")
        boolean hasNext,

        @Schema(description = "Indicates whether a previous page exists.", example = "false")
        boolean hasPrevious

) {
}
