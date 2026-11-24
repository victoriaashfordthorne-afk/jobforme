package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Job.JobApplicationRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobApplicationResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.JobApplicationService;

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
@RequestMapping("/api/job-applications")
@RequiredArgsConstructor
@Tag(
        name = "Job Applications",
        description = "Endpoints for managing job applications."
)
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;

    @PostMapping("/jobs/{jobId}")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Apply for a job",
            description = "Allows an active service provider to apply for an active job using one credit."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Application submitted successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid application or insufficient credits."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Only service providers can apply."),
            @ApiResponse(responseCode = "404", description = "Job or provider profile not found."),
            @ApiResponse(responseCode = "409", description = "Duplicate application.")
    })
    public ResponseEntity<JobApplicationResponseDto> applyForJob(
            @Parameter(description = "ID of the job to apply for.", example = "1")
            @PathVariable Long jobId,

            @Valid @RequestBody JobApplicationRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal) {

        JobApplicationResponseDto response =
                jobApplicationService.applyForJob(
                        jobId,
                        principal.getUserId(),
                        request
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Get my applications",
            description = "Returns all applications submitted by the authenticated service provider."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Applications retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Only service providers can access this endpoint.")
    })
    public ResponseEntity<List<JobApplicationResponseDto>> getMyApplications(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                jobApplicationService.getApplicationsByProvider(
                        principal.getUserId()
                )
        );
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(
            summary = "Get applications for a job",
            description = "Returns applications submitted for a job owned by the authenticated customer."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Applications retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "The customer does not own this job."),
            @ApiResponse(responseCode = "404", description = "Job not found.")
    })
    public ResponseEntity<List<JobApplicationResponseDto>> getApplicationsForJob(
            @Parameter(description = "ID of the job.", example = "1")
            @PathVariable Long jobId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                jobApplicationService.getApplicationsByJob(
                        jobId,
                        principal.getUserId()
                )
        );
    }

    @PatchMapping("/{applicationId}/accept")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(
            summary = "Accept an application",
            description = "Accepts a pending application and marks the corresponding job as filled."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application accepted successfully."),
            @ApiResponse(responseCode = "400", description = "Application cannot be accepted."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "The customer does not own the job."),
            @ApiResponse(responseCode = "404", description = "Application not found.")
    })
    public ResponseEntity<JobApplicationResponseDto> acceptApplication(
            @Parameter(description = "ID of the application.", example = "1")
            @PathVariable Long applicationId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                jobApplicationService.acceptApplication(
                        principal.getUserId(),
                        applicationId
                )
        );
    }

    @PatchMapping("/{applicationId}/reject")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(
            summary = "Reject an application",
            description = "Rejects a pending application for a job owned by the authenticated customer."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application rejected successfully."),
            @ApiResponse(responseCode = "400", description = "Application cannot be rejected."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "The customer does not own the job."),
            @ApiResponse(responseCode = "404", description = "Application not found.")
    })
    public ResponseEntity<JobApplicationResponseDto> rejectApplication(
            @Parameter(description = "ID of the application.", example = "1")
            @PathVariable Long applicationId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                jobApplicationService.rejectApplication(
                        principal.getUserId(),
                        applicationId
                )
        );
    }

    @PatchMapping("/{applicationId}/withdraw")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Withdraw an application",
            description = "Allows a service provider to withdraw their own pending application."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Application withdrawn successfully."),
            @ApiResponse(responseCode = "400", description = "Application cannot be withdrawn."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "The application does not belong to this provider."),
            @ApiResponse(responseCode = "404", description = "Application not found.")
    })
    public ResponseEntity<JobApplicationResponseDto> withdrawApplication(
            @Parameter(description = "ID of the application.", example = "1")
            @PathVariable Long applicationId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                jobApplicationService.withdrawApplication(
                        principal.getUserId(),
                        applicationId
                )
        );
    }
}

