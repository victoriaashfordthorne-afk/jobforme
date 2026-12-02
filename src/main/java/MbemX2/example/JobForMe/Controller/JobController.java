package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Job.JobCreateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.JobService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
@Tag(
        name = "Jobs",
        description = "Endpoints for publishing, browsing and managing jobs."
)
public class JobController {

    private final JobService jobService;

    @PostMapping
    @Operation(
            summary = "Publish a new job",
            description = "Allows an authenticated customer to publish a new job."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Job successfully published."),
            @ApiResponse(responseCode = "400", description = "Invalid job information."),
            @ApiResponse(responseCode = "401", description = "Authentication required.")
    })
    public ResponseEntity<JobResponseDto> createJob(
            @Valid @RequestBody JobCreateRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        JobResponseDto response = jobService.createJob(
                principal.getUserId(),
                request
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(
            summary = "Browse active jobs",
            description = "Returns all currently active jobs. Public access is allowed."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Active jobs retrieved successfully.")
    })
    public ResponseEntity<List<JobResponseDto>> getAllJobs() {

        return ResponseEntity.ok(jobService.getAllJobs());
    }

    @GetMapping("/{jobId}")
    @Operation(
            summary = "Get job details",
            description = "Returns the details of an active job using its ID."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Job retrieved successfully."),
            @ApiResponse(responseCode = "404", description = "Active job not found.")
    })
    public ResponseEntity<JobResponseDto> getJobById(
            @Parameter(description = "Unique identifier of the job.", example = "1")
            @PathVariable Long jobId) {

        return ResponseEntity.ok(jobService.getJobById(jobId));
    }

    @GetMapping("/me")
    @Operation(
            summary = "Get my published jobs",
            description = "Returns all jobs published by the authenticated customer."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Customer jobs retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required.")
    })
    public ResponseEntity<List<JobResponseDto>> getMyJobs(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                jobService.getJobsByCustomer(principal.getUserId())
        );
    }

    @PutMapping("/{jobId}")
    @Operation(
            summary = "Update a job",
            description = "Allows the customer who published a job to update its details."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Job updated successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid request or unauthorized ownership."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "404", description = "Job not found.")
    })
    public ResponseEntity<JobResponseDto> updateJob(
            @Parameter(description = "Unique identifier of the job.", example = "1")
            @PathVariable Long jobId,
            @Valid @RequestBody JobUpdateRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                jobService.updateJob(
                        principal.getUserId(),
                        jobId,
                        request
                )
        );
    }

    @DeleteMapping("/{jobId}")
    @Operation(
            summary = "Delete a job",
            description = "Allows the customer who published a job to soft-delete it. The credit spent on "
                    + "each pending application is given back to its provider, who is notified."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Job deleted and pending applications refunded."),
            @ApiResponse(responseCode = "400", description = "Unknown job or not the job's owner."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "409", description = "The job is already deleted or has an accepted provider.")
    })
    public ResponseEntity<Void> deleteJob(
            @Parameter(description = "Unique identifier of the job.", example = "1")
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal) {

        jobService.deleteJob(principal.getUserId(), jobId);

        return ResponseEntity.noContent().build();
    }
}

