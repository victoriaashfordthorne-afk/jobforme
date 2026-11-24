
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Rating.RatingRequestDto;
import MbemX2.example.JobForMe.Dto.Rating.RatingResponseDto;

import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.Rating;
import MbemX2.example.JobForMe.Entity.User;

import MbemX2.example.JobForMe.Mapper.RatingMapper;

import MbemX2.example.JobForMe.Repository.MissionRepository;
import MbemX2.example.JobForMe.Repository.RatingRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.enums.MissionStatus;

import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class RatingService {

    private final RatingRepository ratingRepository;
    private final MissionRepository missionRepository;
    private final UserRepository userRepository;

    // Submit a rating
    public RatingResponseDto submitRating(
            Long missionId,
            Long reviewerId,
            RatingRequestDto request) {

        Mission mission = findMission(missionId);
        User reviewer = findUser(reviewerId);

        if (mission.getMissionStatus() != MissionStatus.COMPLETED) {
            throw new IllegalStateException(
                    "A mission can only be rated after completion."
            );
        }

        verifyParticipant(mission, reviewerId);

        if (ratingRepository.existsByMissionAndReviewer(mission, reviewer)) {
            throw new IllegalStateException(
                    "You have already submitted a rating for this mission."
            );
        }

        Rating rating = Rating.create(
                mission,
                reviewer,
                request.score(),
                request.comment()
        );

        return RatingMapper.toResponseDto(
                ratingRepository.save(rating)
        );
    }

    // Retrieve ratings for a mission
    @Transactional(readOnly = true)
    public List<RatingResponseDto> getRatingsByMission(
            Long missionId,
            Long userId) {

        Mission mission = findMission(missionId);

        verifyParticipant(mission, userId);

        return ratingRepository.findByMission(mission)
                .stream()
                .map(RatingMapper::toResponseDto)
                .toList();
    }

    // Retrieve ratings submitted by the authenticated user
    @Transactional(readOnly = true)
    public List<RatingResponseDto> getRatingsByReviewer(Long reviewerId) {

        User reviewer = findUser(reviewerId);

        return ratingRepository.findByReviewer(reviewer)
                .stream()
                .map(RatingMapper::toResponseDto)
                .toList();
    }

    // Verify mission participation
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
                    "You are not authorized to access ratings for this mission."
            );
        }
    }

    // Find mission
    private Mission findMission(Long missionId) {

        return missionRepository.findById(missionId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Mission not found with ID: " + missionId
                ));
    }

    // Find user
    private User findUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found with ID: " + userId
                ));
    }
}
