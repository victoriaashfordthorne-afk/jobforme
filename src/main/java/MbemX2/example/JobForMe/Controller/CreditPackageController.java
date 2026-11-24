package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;
import MbemX2.example.JobForMe.Dto.CreditDto.CreditPackageRequestDto;
import MbemX2.example.JobForMe.Service.CreditPackageService;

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
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/credit-packages")
@RequiredArgsConstructor
@Tag(
        name = "Credit Packages",
        description = "Endpoints for viewing and managing service-provider credit packages."
)
public class CreditPackageController {

    private final CreditPackageService creditPackageService;

    // PUBLIC: Get all active packages
    @GetMapping("/active")
    @Operation(
            summary = "Get active credit packages",
            description = "Returns all active credit packages available for purchase by service providers."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Active packages retrieved successfully.")
    })
    public ResponseEntity<List<CreditPackageResponseDto>> getActivePackages() {

        return ResponseEntity.ok(
                creditPackageService.getActivePackages()
        );
    }

    // ADMIN: Get all packages, including inactive ones
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Get all credit packages",
            description = "Allows administrators to retrieve all credit packages, including inactive packages."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Packages retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<CreditPackageResponseDto>> getAllPackages() {

        return ResponseEntity.ok(
                creditPackageService.getAllPackages()
        );
    }

    // ADMIN: Get one package
    @GetMapping("/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Get a credit package",
            description = "Allows an administrator to retrieve a specific credit package."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Package retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Credit package not found.")
    })
    public ResponseEntity<CreditPackageResponseDto> getPackageById(
            @Parameter(description = "Credit package identifier.", example = "1")
            @PathVariable Long packageId
    ) {

        return ResponseEntity.ok(
                creditPackageService.getPackageById(packageId)
        );
    }

    // ADMIN: Create a package
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Create a credit package",
            description = "Allows an administrator to create a new credit package."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Credit package created successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid package information."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<CreditPackageResponseDto> createPackage(
            @Valid @RequestBody CreditPackageRequestDto request
    ) {

        CreditPackageResponseDto response =
                creditPackageService.createPackage(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ADMIN: Update a package
    @PutMapping("/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Update a credit package",
            description = "Allows an administrator to update package details, price, credit quantity, and availability."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credit package updated successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid package information."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Credit package not found.")
    })
    public ResponseEntity<CreditPackageResponseDto> updatePackage(
            @Parameter(description = "Credit package identifier.", example = "1")
            @PathVariable Long packageId,
            @Valid @RequestBody CreditPackageRequestDto request
    ) {

        return ResponseEntity.ok(
                creditPackageService.updatePackage(packageId, request)
        );
    }

    // ADMIN: Activate a package
    @PatchMapping("/{packageId}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Activate a credit package",
            description = "Makes an inactive credit package available for purchase."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Package activated successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Credit package not found.")
    })
    public ResponseEntity<CreditPackageResponseDto> activatePackage(
            @Parameter(description = "Credit package identifier.", example = "1")
            @PathVariable Long packageId
    ) {

        return ResponseEntity.ok(
                creditPackageService.activatePackage(packageId)
        );
    }

    // ADMIN: Deactivate a package
    @PatchMapping("/{packageId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Deactivate a credit package",
            description = "Removes a credit package from the list of packages available for purchase."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Package deactivated successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Credit package not found.")
    })
    public ResponseEntity<CreditPackageResponseDto> deactivatePackage(
            @Parameter(description = "Credit package identifier.", example = "1")
            @PathVariable Long packageId
    ) {

        return ResponseEntity.ok(
                creditPackageService.deactivatePackage(packageId)
        );
    }
}
