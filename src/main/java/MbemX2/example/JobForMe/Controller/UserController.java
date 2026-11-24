
package MbemX2.example.JobForMe.Controller;

import MbemX2.example.JobForMe.Dto.User.UserProfileUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(
        name = "User Management",
        description = "Endpoints for retrieving and managing user profiles."
)
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(
            summary = "Get authenticated user's profile",
            description = "Retrieves the profile of the currently authenticated user using their JWT identity."
    )
    @ApiResponse(responseCode = "200", description = "User profile retrieved successfully.",
            content = @Content(schema = @Schema(implementation = UserResponseDto.class)))
    @ApiResponse(responseCode = "401", description = "Authentication is required.")
    @ApiResponse(responseCode = "404", description = "User profile not found.")
    public ResponseEntity<UserResponseDto> getMyProfile(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserResponseDto response = userService.getUserById(principal.getUserId());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(
            summary = "Update authenticated user's profile",
            description = "Updates editable profile information. Phone number changes are handled separately."
    )
    @ApiResponse(responseCode = "200", description = "Profile updated successfully.",
            content = @Content(schema = @Schema(implementation = UserResponseDto.class)))
    @ApiResponse(responseCode = "400", description = "Invalid profile information.")
    @ApiResponse(responseCode = "401", description = "Authentication is required.")
    @ApiResponse(responseCode = "404", description = "User profile not found.")
    @ApiResponse(responseCode = "409", description = "Email address conflicts with another account.")
    public ResponseEntity<UserResponseDto> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UserProfileUpdateRequestDto request
    ) {
        UserResponseDto response = userService.updateProfile(
                principal.getUserId(),
                request
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Get user by ID",
            description = "Retrieves a user's private account profile by ID. Restricted to administrators."
    )
    @ApiResponse(responseCode = "200", description = "User retrieved successfully.",
            content = @Content(schema = @Schema(implementation = UserResponseDto.class)))
    @ApiResponse(responseCode = "401", description = "Authentication is required.")
    @ApiResponse(responseCode = "403", description = "Administrator privileges are required.")
    @ApiResponse(responseCode = "404", description = "User not found.")
    public ResponseEntity<UserResponseDto> getUserById(
            @Parameter(description = "ID of the user to retrieve.", example = "1")
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Get all users",
            description = "Retrieves all registered users. Restricted to administrators."
    )
    @ApiResponse(responseCode = "200", description = "Users retrieved successfully.")
    @ApiResponse(responseCode = "401", description = "Authentication is required.")
    @ApiResponse(responseCode = "403", description = "Administrator privileges are required.")
    public ResponseEntity<List<UserResponseDto>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }
}
