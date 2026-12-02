package MbemX2.example.JobForMe.Service;


import MbemX2.example.JobForMe.Dto.User.UserSuspensionRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;



import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Entity.UserSuspension;

import MbemX2.example.JobForMe.Mapper.UserSuspensionMapper;

import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Repository.UserSuspensionRepository;

import MbemX2.example.JobForMe.enums.RoleName;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class UserSuspensionService {

    private final UserRepository userRepository;
    private final UserSuspensionRepository userSuspensionRepository;
    private final NotificationService notificationService;

    /**
     * Suspends a user's account.
     */
    public UserSuspensionResponseDto suspendUser(
            Long adminId,
            Long userId,
            UserSuspensionRequestDto request) {

        User admin = findUser(adminId);
        User user = findUser(userId);

        validateAdministrator(admin);

        if (user.getRoles().contains(RoleName.ADMIN)) {
            throw new IllegalStateException(
                    "Administrator accounts cannot be suspended through this operation."
            );
        }

        if (user.getAccountStatus()
                == MbemX2.example.JobForMe.enums.AccountStatus.SUSPENDED) {
            throw new IllegalStateException(
                    "This user account is already suspended."
            );
        }

        UserSuspension suspension = UserSuspension.create(
                user,
                admin,
                request.reason(),
                request.suspensionEndsAt()
        );

        user.suspendAccount();

        userRepository.save(user);

        UserSuspension savedSuspension =
                userSuspensionRepository.save(suspension);

        notificationService.createNotification(
                user.getId(),
                NotificationMessages.accountSuspended(
                        savedSuspension.getReason(), savedSuspension.getSuspensionEndsAt())
        );

        return UserSuspensionMapper.toResponseDto(savedSuspension);
    }

    /**
     * Reactivates a previously suspended user's account.
     */
    public UserSuspensionResponseDto reactivateUser(
            Long adminId,
            Long userId) {

        User admin = findUser(adminId);
        User user = findUser(userId);

        validateAdministrator(admin);

        UserSuspension suspension =
                userSuspensionRepository
                        .findTopByUserAndActiveTrueOrderBySuspendedAtDesc(user)
                        .orElseThrow(() -> new IllegalStateException(
                                "No active suspension was found for this user."
                        ));

        suspension.reactivate();
        user.reactivateAccount();

        userRepository.save(user);

        UserSuspension savedSuspension =
                userSuspensionRepository.save(suspension);

        notificationService.createNotification(user.getId(), NotificationMessages.accountReactivated());

        return UserSuspensionMapper.toResponseDto(savedSuspension);
    }

    /**
     * Retrieves a suspension record by its ID.
     */
    @Transactional(readOnly = true)
    public UserSuspensionResponseDto getSuspensionById(Long suspensionId) {

        UserSuspension suspension =
                userSuspensionRepository.findById(suspensionId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Suspension record not found."
                        ));

        return UserSuspensionMapper.toResponseDto(suspension);
    }

    /**
     * Retrieves all suspension records belonging to a user.
     */
    @Transactional(readOnly = true)
    public List<UserSuspensionResponseDto> getSuspensionsByUser(
            Long userId) {

        User user = findUser(userId);

        return userSuspensionRepository
                .findByUserOrderBySuspendedAtDesc(user)
                .stream()
                .map(UserSuspensionMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves all currently active suspension records.
     */
    @Transactional(readOnly = true)
    public List<UserSuspensionResponseDto> getActiveSuspensions() {

        return userSuspensionRepository.findByActiveTrue()
                .stream()
                .map(UserSuspensionMapper::toResponseDto)
                .toList();
    }

    private User findUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found."
                ));
    }

    private void validateAdministrator(User admin) {

        if (!admin.getRoles().contains(RoleName.ADMIN)) {
            throw new SecurityException(
                    "Only administrators can perform this operation."
            );
        }
    }
}

