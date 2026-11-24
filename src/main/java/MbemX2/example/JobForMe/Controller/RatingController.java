package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Rating.RatingRequestDto;
import MbemX2.example.JobForMe.Dto.Rating.RatingResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.RatingService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ratings")
@RequiredArgsConstructor
@Tag(
        name = "Ratings",
        description = "Submit and retrieve ratings for completed missions."
)
public class RatingController {

    private final RatingService ratingService;

    // Submit a rating
    @PostMapping("/missions/{missionId}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Submit a mission rating",
            description = "Allows the customer or assigned service provider to rate a completed mission. Each participant can submit only one rating."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Rating submitted successfully."
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Mission is not completed, rating already exists, or rating data is invalid."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required."
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "User is not a participant in this mission."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Mission or user not found."
            )
    })
    public ResponseEntity<RatingResponseDto> submitRating(

            @Parameter(
                    description = "ID of the completed mission.",
                    example = "1"
            )
            @PathVariable Long missionId,

            @Valid
            @RequestBody RatingRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal) {

        RatingResponseDto response = ratingService.submitRating(
                missionId,
                principal.getUserId(),
                request
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get ratings for a mission
    @GetMapping("/missions/{missionId}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Get ratings for a mission",
            description = "Retrieves ratings associated with a mission for one of its participants."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Ratings retrieved successfully."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required."
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "User is not a participant in this mission."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Mission not found."
            )
    })
    public ResponseEntity<List<RatingResponseDto>> getRatingsByMission(

            @Parameter(
                    description = "ID of the mission.",
                    example = "1"
            )
            @PathVariable Long missionId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                ratingService.getRatingsByMission(
                        missionId,
                        principal.getUserId()
                )
        );
    }

    // Get ratings submitted by the authenticated user
    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Get my submitted ratings",
            description = "Retrieves all ratings submitted by the authenticated user."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "User ratings retrieved successfully."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required."
            )
    })
    public ResponseEntity<List<RatingResponseDto>> getMyRatings(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                ratingService.getRatingsByReviewer(
                        principal.getUserId()
                )
        );
    }
}

