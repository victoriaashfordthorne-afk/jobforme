package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Mission.MissionResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.MissionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/missions")
@RequiredArgsConstructor
@Tag(
        name = "Missions",
        description = "Manage missions between customers and service providers."
)
public class MissionController {

    private final MissionService missionService;

    // Create mission
    @PostMapping("/applications/{applicationId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(
            summary = "Create a mission",
            description = "Creates a mission from an accepted application belonging to the authenticated customer."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Mission created successfully."),
            @ApiResponse(responseCode = "400", description = "Application has not been accepted or a mission already exists."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Customer does not own the job."),
            @ApiResponse(responseCode = "404", description = "Application not found.")
    })
    public ResponseEntity<MissionResponseDto> createMission(

            @Parameter(description = "ID of the accepted application.", example = "1")
            @PathVariable Long applicationId,

            @AuthenticationPrincipal UserPrincipal principal) {

        MissionResponseDto response =
                missionService.createMission(
                        applicationId,
                        principal.getUserId()
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get mission
    @GetMapping("/{missionId}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Get mission details",
            description = "Retrieves mission details for the authenticated customer or assigned provider."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Mission retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "User is not a participant in this mission."),
            @ApiResponse(responseCode = "404", description = "Mission not found.")
    })
    public ResponseEntity<MissionResponseDto> getMissionById(

            @Parameter(description = "Mission ID.", example = "1")
            @PathVariable Long missionId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                missionService.getMissionById(
                        missionId,
                        principal.getUserId()
                )
        );
    }

    // Start mission
    @PatchMapping("/{missionId}/start")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Start a mission",
            description = "Starts an agreed mission for one of its participants."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Mission started successfully."),
            @ApiResponse(responseCode = "400", description = "Mission cannot be started in its current status."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "User is not a participant."),
            @ApiResponse(responseCode = "404", description = "Mission not found.")
    })
    public ResponseEntity<MissionResponseDto> startMission(

            @Parameter(description = "Mission ID.", example = "1")
            @PathVariable Long missionId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                missionService.startMission(
                        missionId,
                        principal.getUserId()
                )
        );
    }

    // Request cancellation
    @PatchMapping("/{missionId}/cancellation")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Request mission cancellation",
            description = "Allows a customer or assigned provider to request cancellation with a reason."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cancellation requested successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid cancellation request."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "User is not a participant."),
            @ApiResponse(responseCode = "404", description = "Mission not found.")
    })
    public ResponseEntity<MissionResponseDto> requestCancellation(

            @Parameter(description = "Mission ID.", example = "1")
            @PathVariable Long missionId,

            @Parameter(description = "Reason for cancellation.", example = "The customer is no longer available.")
            @RequestParam String reason,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                missionService.requestCancellation(
                        missionId,
                        principal.getUserId(),
                        reason
                )
        );
    }

    // Review cancellation
    @PatchMapping("/{missionId}/cancellation/review")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Review cancellation request",
            description = "Allows the other mission participant to approve or reject a cancellation request."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cancellation request reviewed successfully."),
            @ApiResponse(responseCode = "400", description = "Cancellation review is invalid."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "User cannot review this cancellation request."),
            @ApiResponse(responseCode = "404", description = "Mission not found.")
    })
    public ResponseEntity<MissionResponseDto> reviewCancellation(

            @Parameter(description = "Mission ID.", example = "1")
            @PathVariable Long missionId,

            @Parameter(description = "Whether cancellation is approved.", example = "true")
            @RequestParam boolean approved,

            @Parameter(description = "Optional response to the cancellation request.")
            @RequestParam(required = false) String response,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                missionService.reviewCancellation(
                        missionId,
                        principal.getUserId(),
                        approved,
                        response
                )
        );
    }

    // Confirm completion
    @PatchMapping("/{missionId}/confirm-completion")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'SERVICE_PROVIDER')")
    @Operation(
            summary = "Confirm mission completion",
            description = "Allows the customer or assigned provider to confirm completion. The mission becomes completed only after both parties confirm."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Completion confirmation recorded successfully."),
            @ApiResponse(responseCode = "400", description = "Mission cannot be marked as completed."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "User is not a participant."),
            @ApiResponse(responseCode = "404", description = "Mission not found.")
    })
    public ResponseEntity<MissionResponseDto> confirmCompletion(

            @Parameter(description = "Mission ID.", example = "1")
            @PathVariable Long missionId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                missionService.confirmCompletion(
                        missionId,
                        principal.getUserId()
                )
        );
    }
}

