
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.User.UserProfileUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;

import MbemX2.example.JobForMe.Entity.User;

import MbemX2.example.JobForMe.Mapper.UserMapper;
import MbemX2.example.JobForMe.Repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;

    /**
     * Registers a user after successful OTP verification.
     *
     * The passwordHash must already be BCrypt encoded.
     */
    public UserResponseDto registerVerifiedUser(
            String fullName,
            String phoneNumber,
            String email,
            String passwordHash
    ) {

        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalArgumentException(
                    "An account already exists with this phone number."
            );
        }

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "An account already exists with this email address."
            );
        }

        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException(
                    "A valid password hash is required."
            );
        }

        User user = User.createAfterPhoneVerification(
                fullName,
                phoneNumber,
                email
        );

        // Store the BCrypt hash, never the raw password.
        user.updatePasswordHash(passwordHash);

        User savedUser = userRepository.save(user);

        return UserMapper.toResponseDto(savedUser);
    }

    /**
     * Retrieves a user by their ID.
     */
    @Transactional(readOnly = true)
    public UserResponseDto getUserById(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found with ID: " + userId
                ));

        return UserMapper.toResponseDto(user);
    }

    /**
     * Retrieves a user by their phone number.
     */
    @Transactional(readOnly = true)
    public UserResponseDto getUserByPhoneNumber(String phoneNumber) {

        User user = userRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found with phone number: " + phoneNumber
                ));

        return UserMapper.toResponseDto(user);
    }

    /**
     * Retrieves all users.
     */
    @Transactional(readOnly = true)
    public List<UserResponseDto> getAllUsers() {

        return userRepository.findAll()
                .stream()
                .map(UserMapper::toResponseDto)
                .toList();
    }

    /**
     * Updates editable profile information.
     */
    public UserResponseDto updateProfile(
            Long userId,
            UserProfileUpdateRequestDto request
    ) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found with ID: " + userId
                ));

        user.updateProfile(
                request.fullName(),
                request.email(),
                request.profilePhoto()
        );

        User updatedUser = userRepository.save(user);

        return UserMapper.toResponseDto(updatedUser);
    }

    /**
     * Registers a new user after Google authentication
     * and successful phone number verification.
     *
     * Google-only users do not need a password.
     */
    public UserResponseDto registerGoogleVerifiedUser(
            String fullName,
            String phoneNumber,
            String email,
            String googleSubject,
            String profilePhoto
    ) {

        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalArgumentException(
                    "An account already exists with this phone number."
            );
        }

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "An account already exists with this email address."
            );
        }

        User user = User.createAfterPhoneVerification(
                fullName,
                phoneNumber,
                email
        );

        user.linkGoogleAccount(googleSubject);
        user.updateProfilePhoto(profilePhoto);

        User savedUser = userRepository.save(user);

        return UserMapper.toResponseDto(savedUser);
    }
}
