package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.PhoneChange.PhoneChangeRequestDto;
import MbemX2.example.JobForMe.Dto.PhoneChange.PhoneChangeResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpRequestDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;

import MbemX2.example.JobForMe.Entity.PhoneChangeRequest;
import MbemX2.example.JobForMe.Entity.User;

import MbemX2.example.JobForMe.Mapper.PhoneChangeRequestMapper;

import MbemX2.example.JobForMe.Repository.PhoneChangeRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.enums.RoleName;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PhoneChangeService {

    private final PhoneChangeRequestRepository phoneChangeRequestRepository;
    private final UserRepository userRepository;
    private final OtpVerificationService otpVerificationService;

    /**
     * Requests a phone number change and sends an OTP
     * to the new phone number.
     */
    public PhoneChangeResponseDto requestPhoneChange(
            Long userId,
            PhoneChangeRequestDto request) {

        User user = findUser(userId);

        String newPhoneNumber = request.newPhoneNumber().trim();

        if (userRepository.existsByPhoneNumber(newPhoneNumber)) {
            throw new IllegalArgumentException(
                    "This phone number is already registered."
            );
        }

        if (phoneChangeRequestRepository.existsByNewPhoneNumberAndStatus(
                newPhoneNumber, "PENDING")) {

            throw new IllegalStateException(
                    "A pending phone change request already exists for this number."
            );
        }

        // Send OTP to the new phone number.
        otpVerificationService.sendOtp(
                new OtpRequestDto(
                        newPhoneNumber,
                        OtpPurpose.PHONE_NUMBER_CHANGE
                )
        );

        PhoneChangeRequest phoneChangeRequest =
                PhoneChangeRequest.create(user, newPhoneNumber);

        PhoneChangeRequest savedRequest =
                phoneChangeRequestRepository.save(phoneChangeRequest);

        return PhoneChangeRequestMapper.toResponseDto(savedRequest);
    }

    /**
     * Verifies the OTP sent to the requested new phone number.
     */
    public PhoneChangeResponseDto verifyNewPhoneNumber(
            Long userId,
            String otpCode) {

        User user = findUser(userId);

        PhoneChangeRequest request =
                phoneChangeRequestRepository
                        .findByUserOrderByCreatedAtDesc(user)
                        .stream()
                        .filter(item -> "PENDING".equals(item.getStatus()))
                        .filter(item -> !Boolean.TRUE.equals(item.getNewPhoneVerified()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException(
                                "No pending phone change request was found."
                        ));

        boolean verified = otpVerificationService.verifyOtp(
                new OtpVerificationRequestDto(
                        request.getNewPhoneNumber(),
                        otpCode,
                        OtpPurpose.PHONE_NUMBER_CHANGE
                )
        );

        if (!verified) {
            throw new IllegalArgumentException(
                    "Invalid or expired OTP."
            );
        }

        request.markNewPhoneAsVerified();

        PhoneChangeRequest savedRequest =
                phoneChangeRequestRepository.save(request);

        return PhoneChangeRequestMapper.toResponseDto(savedRequest);
    }

    /**
     * Allows an administrator to approve or reject a phone change.
     */
    public PhoneChangeResponseDto reviewPhoneChangeRequest(
            Long adminId,
            Long requestId,
            boolean approved,
            String adminResponse) {

        User admin = findUser(adminId);

        if (!admin.getRoles().contains(RoleName.ADMIN)) {
            throw new SecurityException(
                    "Only administrators can review phone change requests."
            );
        }

        PhoneChangeRequest request =
                phoneChangeRequestRepository.findById(requestId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Phone change request not found."
                        ));

        if (approved) {

            if (userRepository.existsByPhoneNumber(
                    request.getNewPhoneNumber())) {

                throw new IllegalStateException(
                        "This phone number is already registered by another user."
                );
            }

            if (!Boolean.TRUE.equals(request.getNewPhoneVerified())) {
                throw new IllegalStateException(
                        "The new phone number must be verified first."
                );
            }

            User user = request.getUser();

            user.changePhoneNumber(request.getNewPhoneNumber());

            request.approve(admin, adminResponse);

            userRepository.save(user);

        } else {

            request.reject(admin, adminResponse);
        }

        PhoneChangeRequest savedRequest =
                phoneChangeRequestRepository.save(request);

        return PhoneChangeRequestMapper.toResponseDto(savedRequest);
    }

    /**
     * Retrieves a phone change request by its ID.
     */
    @Transactional(readOnly = true)
    public PhoneChangeResponseDto getRequestById(Long requestId) {

        PhoneChangeRequest request =
                phoneChangeRequestRepository.findById(requestId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Phone change request not found."
                        ));

        return PhoneChangeRequestMapper.toResponseDto(request);
    }

    /**
     * Retrieves all phone change requests belonging to a user.
     */
    @Transactional(readOnly = true)
    public java.util.List<PhoneChangeResponseDto> getRequestsByUser(
            Long userId) {

        User user = findUser(userId);

        return phoneChangeRequestRepository
                .findByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(PhoneChangeRequestMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves requests by their status.
     */
    @Transactional(readOnly = true)
    public java.util.List<PhoneChangeResponseDto> getRequestsByStatus(
            String status) {

        return phoneChangeRequestRepository.findByStatus(status)
                .stream()
                .map(PhoneChangeRequestMapper::toResponseDto)
                .toList();
    }

    private User findUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found."
                ));
    }
}

