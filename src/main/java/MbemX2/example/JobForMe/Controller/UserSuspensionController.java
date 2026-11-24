
package MbemX2.example.JobForMe.Controller;

import MbemX2.example.JobForMe.Dto.User.UserSuspensionRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.UserSuspensionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/suspensions")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(
        name = "User Suspensions",
        description = "Administrator endpoints for suspending and reactivating user accounts."
)
public class UserSuspensionController {

    private final UserSuspensionService userSuspensionService;

    @PostMapping("/users/{userId}")
    @Operation(
            summary = "Suspend a user account",
            description = "Suspends a user's account and creates a suspension record."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "User account suspended successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid suspension request or account already suspended."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator privileges required."),
            @ApiResponse(responseCode = "404", description = "User not found."),
            @ApiResponse(responseCode = "409", description = "User account cannot be suspended.")
    })
    public ResponseEntity<UserSuspensionResponseDto> suspendUser(
            @Parameter(description = "Identifier of the user to suspend.", example = "5")
            @PathVariable Long userId,
            @Valid @RequestBody UserSuspensionRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserSuspensionResponseDto response =
                userSuspensionService.suspendUser(
                        principal.getUserId(),
                        userId,
                        request
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/users/{userId}/reactivate")
    @Operation(
            summary = "Reactivate a user account",
            description = "Reactivates a suspended user account and closes its active suspension record."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User account reactivated successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator privileges required."),
            @ApiResponse(responseCode = "404", description = "User not found."),
            @ApiResponse(responseCode = "409", description = "No active suspension exists for this user.")
    })
    public ResponseEntity<UserSuspensionResponseDto> reactivateUser(
            @Parameter(description = "Identifier of the user to reactivate.", example = "5")
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(
                userSuspensionService.reactivateUser(
                        principal.getUserId(),
                        userId
                )
        );
    }

    @GetMapping("/{suspensionId}")
    @Operation(
            summary = "Get a suspension record",
            description = "Retrieves a suspension record using its unique identifier."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Suspension record retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator privileges required."),
            @ApiResponse(responseCode = "404", description = "Suspension record not found.")
    })
    public ResponseEntity<UserSuspensionResponseDto> getSuspensionById(
            @Parameter(description = "Suspension record identifier.", example = "1")
            @PathVariable Long suspensionId
    ) {
        return ResponseEntity.ok(
                userSuspensionService.getSuspensionById(suspensionId)
        );
    }

    @GetMapping("/users/{userId}")
    @Operation(
            summary = "Get a user's suspension history",
            description = "Returns all suspension records belonging to a specified user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Suspension history retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator privileges required."),
            @ApiResponse(responseCode = "404", description = "User not found.")
    })
    public ResponseEntity<List<UserSuspensionResponseDto>> getSuspensionsByUser(
            @Parameter(description = "Identifier of the user.", example = "5")
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(
                userSuspensionService.getSuspensionsByUser(userId)
        );
    }
}
