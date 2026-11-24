
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileRequestDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileResponseDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderSummaryDto;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.ProviderProfileMapper;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.ProviderStatus;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProviderProfileService {

    private final ProviderProfileRepository providerProfileRepository;
    private final UserRepository userRepository;
    private final CreditService creditService;

    /**
     * Creates a provider profile for an existing user.
     */
    public ProviderProfileResponseDto createProfile(
            Long userId,
            ProviderProfileRequestDto request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found with ID: " + userId
                ));

        if (providerProfileRepository.existsByUser(user)) {
            throw new IllegalArgumentException(
                    "This user already has a provider profile."
            );
        }

        ProviderProfile profile = ProviderProfile.create(
                user,
                request.neighborhood(),
                request.skills()
        );

        ProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        return ProviderProfileMapper.toResponseDto(savedProfile);
    }

    /**
     * Retrieves a provider profile by its ID.
     */
    @Transactional(readOnly = true)
    public ProviderProfileResponseDto getProfileById(Long profileId) {

        ProviderProfile profile = providerProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found with ID: " + profileId
                ));

        return ProviderProfileMapper.toResponseDto(profile);
    }

    /**
     * Retrieves a provider profile using its user ID.
     */
    @Transactional(readOnly = true)
    public ProviderProfileResponseDto getProfileByUserId(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found with ID: " + userId
                ));

        ProviderProfile profile = providerProfileRepository.findByUser(user)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found for this user."
                ));

        return ProviderProfileMapper.toResponseDto(profile);
    }

    /**
     * Retrieves all provider profiles.
     */
    @Transactional(readOnly = true)
    public List<ProviderProfileResponseDto> getAllProfiles() {

        return providerProfileRepository.findAll()
                .stream()
                .map(ProviderProfileMapper::toResponseDto)
                .toList();
    }

    /**
     * Activates a provider profile by its profile ID.
     * Grants SERVICE_PROVIDER role and awards five initial credits only once.
     */
    public ProviderProfileResponseDto activateProfile(Long profileId) {

        ProviderProfile profile = providerProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found."
                ));

        if (profile.getProviderStatus() != ProviderStatus.ACTIVE) {
            profile.activate();
        }

        User user = profile.getUser();

        // Grant SERVICE_PROVIDER without removing CUSTOMER.
        user.grantServiceProviderRole();
        userRepository.save(user);

        ProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        // Award the initial five credits only once.
        creditService.awardInitialBonus(user.getId());

        return ProviderProfileMapper.toResponseDto(savedProfile);
    }

    /**
     * Suspends an active provider profile.
     * Removes SERVICE_PROVIDER while preserving other user roles.
     */
    public ProviderProfileResponseDto suspendProfile(Long profileId) {

        ProviderProfile profile = providerProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found."
                ));

        profile.suspend();

        User user = profile.getUser();

        // Remove provider privileges without removing CUSTOMER.
        user.revokeServiceProviderRole();
        userRepository.save(user);

        ProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        return ProviderProfileMapper.toResponseDto(savedProfile);
    }

    /**
     * Updates an existing provider profile.
     */
    public ProviderProfileResponseDto updateProfile(
            Long userId,
            ProviderProfileRequestDto request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found with ID: " + userId
                ));

        ProviderProfile profile = providerProfileRepository.findByUser(user)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found for this user."
                ));

        profile.updateProfile(
                request.neighborhood(),
                request.skills()
        );

        return ProviderProfileMapper.toResponseDto(
                providerProfileRepository.save(profile)
        );
    }

    /**
     * Retrieves a public provider profile.
     */
    @Transactional(readOnly = true)
    public ProviderSummaryDto getPublicProfileById(Long profileId) {

        ProviderProfile profile = providerProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found with ID: " + profileId
                ));

        return ProviderProfileMapper.toSummaryDto(profile);
    }

    /**
     * Retrieves all active public provider profiles.
     */
    @Transactional(readOnly = true)
    public List<ProviderSummaryDto> getAllPublicProfiles() {

        return providerProfileRepository.findAll()
                .stream()
                .filter(profile ->
                        profile.getProviderStatus() == ProviderStatus.ACTIVE
                )
                .map(ProviderProfileMapper::toSummaryDto)
                .toList();
    }

    /**
     * Activates the authenticated user's provider profile.
     * Grants SERVICE_PROVIDER role and awards five initial credits only once.
     */
    public ProviderProfileResponseDto activateMyProfile(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found."
                ));

        ProviderProfile profile = providerProfileRepository.findByUser(user)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found."
                ));

        if (profile.getProviderStatus() != ProviderStatus.ACTIVE) {
            profile.activate();
        }

        // Grant SERVICE_PROVIDER without removing CUSTOMER.
        user.grantServiceProviderRole();
        userRepository.save(user);

        ProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        // Award the initial five credits only once.
        creditService.awardInitialBonus(userId);

        return ProviderProfileMapper.toResponseDto(savedProfile);
    }
}
