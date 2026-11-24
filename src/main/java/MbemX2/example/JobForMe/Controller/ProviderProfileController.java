package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileRequestDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileResponseDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderSummaryDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.ProviderProfileService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/provider-profiles")
@RequiredArgsConstructor
@Tag(
        name = "Provider Profiles",
        description = "Endpoints for managing and viewing service-provider profiles."
)
public class ProviderProfileController {

    private final ProviderProfileService providerProfileService;

    @PostMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(
            summary = "Create my provider profile",
            description = "Creates a provider profile for the currently authenticated user."
    )
    @ApiResponse(
            responseCode = "201",
            description = "Provider profile created successfully.",
            content = @Content(schema = @Schema(
                    implementation = ProviderProfileResponseDto.class
            ))
    )
    @ApiResponse(responseCode = "400", description = "Invalid profile information or profile already exists.")
    @ApiResponse(responseCode = "401", description = "Authentication required.")
    public ResponseEntity<ProviderProfileResponseDto> createMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ProviderProfileRequestDto request
    ) {

        ProviderProfileResponseDto response =
                providerProfileService.createProfile(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }



    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(
            summary = "Get my provider profile",
            description = "Retrieves the provider profile belonging to the authenticated user."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Provider profile retrieved successfully.",
            content = @Content(schema = @Schema(
                    implementation = ProviderProfileResponseDto.class
            ))
    )
    @ApiResponse(responseCode = "401", description = "Authentication required.")
    @ApiResponse(responseCode = "404", description = "Provider profile not found.")
    public ResponseEntity<ProviderProfileResponseDto> getMyProfile(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                providerProfileService.getProfileByUserId(
                        principal.getUserId()
                )
        );
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(
            summary = "Update my provider profile",
            description = "Updates the authenticated user's provider neighborhood and skills."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Provider profile updated successfully.",
            content = @Content(schema = @Schema(
                    implementation = ProviderProfileResponseDto.class
            ))
    )
    @ApiResponse(responseCode = "400", description = "Invalid profile information.")
    @ApiResponse(responseCode = "401", description = "Authentication required.")
    @ApiResponse(responseCode = "404", description = "Provider profile not found.")
    public ResponseEntity<ProviderProfileResponseDto> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ProviderProfileRequestDto request
    ) {

        return ResponseEntity.ok(
                providerProfileService.updateProfile(
                        principal.getUserId(),
                        request
                )
        );
    }



    @PostMapping("/me/activate")
    @PreAuthorize("isAuthenticated()")
    @Operation(
            summary = "Activate my provider profile",
            description = "Activates the authenticated user's provider profile after verifying that a profile photo, neighborhood, and at least one skill are provided."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Provider profile activated successfully.",
            content = @Content(schema = @Schema(
                    implementation = ProviderProfileResponseDto.class
            ))
    )
    @ApiResponse(responseCode = "400", description = "Profile does not meet activation requirements.")
    @ApiResponse(responseCode = "401", description = "Authentication required.")
    @ApiResponse(responseCode = "404", description = "Provider profile not found.")
    public ResponseEntity<ProviderProfileResponseDto> activateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                providerProfileService.activateMyProfile(
                        principal.getUserId()
                )
        );
    }


    @GetMapping("/{profileId}")
    @Operation(
            summary = "Get public provider profile",
            description = "Retrieves the public information of an active service provider."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Public provider profile retrieved successfully.",
            content = @Content(schema = @Schema(
                    implementation = ProviderSummaryDto.class
            ))
    )
    @ApiResponse(responseCode = "404", description = "Provider profile not found.")
    public ResponseEntity<ProviderSummaryDto> getPublicProfile(
            @Parameter(
                    description = "Unique provider profile ID.",
                    example = "1"
            )
            @PathVariable Long profileId
    ) {

        return ResponseEntity.ok(
                providerProfileService.getPublicProfileById(profileId)
        );
    }

    @GetMapping
    @Operation(
            summary = "Browse service providers",
            description = "Retrieves public profiles of all active service providers."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Provider profiles retrieved successfully."
    )
    public ResponseEntity<List<ProviderSummaryDto>> getAllPublicProfiles() {

        return ResponseEntity.ok(
                providerProfileService.getAllPublicProfiles()
        );
    }
}

