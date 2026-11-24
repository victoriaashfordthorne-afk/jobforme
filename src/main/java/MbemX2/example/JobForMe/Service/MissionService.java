
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Mission.MissionResponseDto;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.MissionMapper;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.MissionRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.ApplicationStatus;

import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class MissionService {

    private final MissionRepository missionRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;

    // Create a mission from an accepted application
    public MissionResponseDto createMission(
            Long applicationId,
            Long customerId) {

        JobApplication application =
                jobApplicationRepository.findById(applicationId)
                        .orElseThrow(() -> new EntityNotFoundException(
                                "Job application not found."
                        ));

        if (!application.getJob().getCustomer().getId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "Only the customer who owns this job can create its mission."
            );
        }

        if (application.getStatus() != ApplicationStatus.ACCEPTED) {
            throw new IllegalStateException(
                    "A mission can only be created from an accepted application."
            );
        }

        if (missionRepository.existsByApplication(application)) {
            throw new IllegalStateException(
                    "A mission already exists for this application."
            );
        }

        Mission mission = Mission.create(application);

        return MissionMapper.toResponseDto(
                missionRepository.save(mission)
        );
    }

    // Retrieve a mission
    @Transactional(readOnly = true)
    public MissionResponseDto getMissionById(
            Long missionId,
            Long userId) {

        Mission mission = findMission(missionId);

        verifyParticipant(mission, userId);

        return MissionMapper.toResponseDto(mission);
    }

    // Start a mission
    public MissionResponseDto startMission(
            Long missionId,
            Long userId) {

        Mission mission = findMission(missionId);

        verifyParticipant(mission, userId);

        mission.start();

        return MissionMapper.toResponseDto(mission);
    }

    // Request cancellation
    public MissionResponseDto requestCancellation(
            Long missionId,
            Long requesterId,
            String reason) {

        Mission mission = findMission(missionId);

        User requester = findUser(requesterId);

        verifyParticipant(mission, requesterId);

        mission.requestCancellation(requester, reason);

        return MissionMapper.toResponseDto(mission);
    }

    // Review cancellation
    public MissionResponseDto reviewCancellation(
            Long missionId,
            Long reviewerId,
            boolean approved,
            String response) {

        Mission mission = findMission(missionId);

        User reviewer = findUser(reviewerId);

        verifyParticipant(mission, reviewerId);

        mission.reviewCancellation(reviewer, approved, response);

        return MissionMapper.toResponseDto(mission);
    }

    // Confirm completion
    public MissionResponseDto confirmCompletion(
            Long missionId,
            Long confirmerId) {

        Mission mission = findMission(missionId);

        User confirmer = findUser(confirmerId);

        verifyParticipant(mission, confirmerId);

        mission.confirmCompletion(confirmer);

        return MissionMapper.toResponseDto(mission);
    }

    // Find a mission
    private Mission findMission(Long missionId) {

        return missionRepository.findById(missionId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Mission not found with ID: " + missionId
                ));
    }

    // Find a user
    private User findUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with ID: " + userId
                ));
    }

    // Verify that the user participates in this mission
    private void verifyParticipant(Mission mission, Long userId) {

        Long customerId = mission.getApplication()
                .getJob()
                .getCustomer()
                .getId();

        Long providerId = mission.getApplication()
                .getProviderProfile()
                .getUser()
                .getId();

        if (!customerId.equals(userId) && !providerId.equals(userId)) {
            throw new IllegalArgumentException(
                    "You are not authorized to access this mission."
            );
        }
    }
}
