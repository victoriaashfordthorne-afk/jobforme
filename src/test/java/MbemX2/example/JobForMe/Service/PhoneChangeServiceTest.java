package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.PhoneChange.PhoneChangeRequestDto;
import MbemX2.example.JobForMe.Dto.PhoneChange.PhoneChangeResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpRequestDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import MbemX2.example.JobForMe.Entity.PhoneChangeRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.PhoneChangeRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PhoneChangeServiceTest {

    @Mock
    private PhoneChangeRequestRepository phoneChangeRequestRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OtpVerificationService otpVerificationService;

    @InjectMocks
    private PhoneChangeService phoneChangeService;

    private User user;
    private User admin;

    private static final Long USER_ID = 1L;
    private static final Long ADMIN_ID = 2L;
    private static final Long REQUEST_ID = 10L;

    private static final String OLD_PHONE = "+237690123456";
    private static final String NEW_PHONE = "+237677123456";
    private static final String OTP_CODE = "123456";

    @BeforeEach
    void setUp() {

        user = User.createCustomer(
                "John Mbarga",
                OLD_PHONE,
                "john@example.com"
        );

        admin = User.createCustomer(
                "Admin User",
                "+237699999999",
                "admin@example.com"
        );

        admin.getRoles().add(RoleName.ADMIN);
    }

    private PhoneChangeRequest createPendingRequest() {
        return PhoneChangeRequest.create(user, NEW_PHONE);
    }

    private PhoneChangeRequest createVerifiedRequest() {

        PhoneChangeRequest request = createPendingRequest();
        request.markNewPhoneAsVerified();

        return request;
    }

    // =====================================================
    // REQUEST PHONE CHANGE
    // =====================================================

    @Test
    void requestPhoneChangeShouldSucceed() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByPhoneNumber(NEW_PHONE))
                .thenReturn(false);

        when(phoneChangeRequestRepository
                .existsByNewPhoneNumberAndStatus(NEW_PHONE, "PENDING"))
                .thenReturn(false);

        when(phoneChangeRequestRepository.save(any(PhoneChangeRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PhoneChangeRequestDto requestDto =
                new PhoneChangeRequestDto(NEW_PHONE);

        PhoneChangeResponseDto response =
                phoneChangeService.requestPhoneChange(USER_ID, requestDto);

        assertNotNull(response);
        assertEquals(OLD_PHONE, response.oldPhoneNumber());
        assertEquals(NEW_PHONE, response.newPhoneNumber());
        assertEquals("PENDING", response.status());
        assertFalse(response.newPhoneVerified());

        verify(otpVerificationService).sendOtp(
                new OtpRequestDto(NEW_PHONE, OtpPurpose.PHONE_NUMBER_CHANGE)
        );

        verify(phoneChangeRequestRepository).save(any(PhoneChangeRequest.class));
    }

    @Test
    void requestPhoneChangeShouldFailWhenUserDoesNotExist() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.empty());

        PhoneChangeRequestDto requestDto =
                new PhoneChangeRequestDto(NEW_PHONE);

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.requestPhoneChange(USER_ID, requestDto)
        );

        verifyNoInteractions(otpVerificationService);
    }

    @Test
    void requestPhoneChangeShouldFailWhenPhoneAlreadyRegistered() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByPhoneNumber(NEW_PHONE))
                .thenReturn(true);

        PhoneChangeRequestDto requestDto =
                new PhoneChangeRequestDto(NEW_PHONE);

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.requestPhoneChange(USER_ID, requestDto)
        );

        verifyNoInteractions(otpVerificationService);
        verify(phoneChangeRequestRepository, never())
                .save(any(PhoneChangeRequest.class));
    }

    @Test
    void requestPhoneChangeShouldFailWhenPendingRequestAlreadyExists() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByPhoneNumber(NEW_PHONE))
                .thenReturn(false);

        when(phoneChangeRequestRepository
                .existsByNewPhoneNumberAndStatus(NEW_PHONE, "PENDING"))
                .thenReturn(true);

        PhoneChangeRequestDto requestDto =
                new PhoneChangeRequestDto(NEW_PHONE);

        assertThrows(
                IllegalStateException.class,
                () -> phoneChangeService.requestPhoneChange(USER_ID, requestDto)
        );

        verifyNoInteractions(otpVerificationService);
    }

    @Test
    void requestPhoneChangeShouldFailWhenNewNumberIsSameAsCurrentNumber() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByPhoneNumber(OLD_PHONE))
                .thenReturn(false);

        when(phoneChangeRequestRepository
                .existsByNewPhoneNumberAndStatus(OLD_PHONE, "PENDING"))
                .thenReturn(false);

        PhoneChangeRequestDto requestDto =
                new PhoneChangeRequestDto(OLD_PHONE);

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.requestPhoneChange(USER_ID, requestDto)
        );

        verify(phoneChangeRequestRepository, never())
                .save(any(PhoneChangeRequest.class));
    }

    // =====================================================
    // VERIFY NEW PHONE NUMBER
    // =====================================================

    @Test
    void verifyNewPhoneNumberShouldSucceed() {

        PhoneChangeRequest request = createPendingRequest();

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(phoneChangeRequestRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of(request));

        when(otpVerificationService.verifyOtp(
                any(OtpVerificationRequestDto.class)))
                .thenReturn(true);

        when(phoneChangeRequestRepository.save(request))
                .thenReturn(request);

        PhoneChangeResponseDto response =
                phoneChangeService.verifyNewPhoneNumber(USER_ID, OTP_CODE);

        assertNotNull(response);
        assertTrue(response.newPhoneVerified());

        verify(otpVerificationService).verifyOtp(
                new OtpVerificationRequestDto(
                        NEW_PHONE,
                        OTP_CODE,
                        OtpPurpose.PHONE_NUMBER_CHANGE
                )
        );

        verify(phoneChangeRequestRepository).save(request);
    }

    @Test
    void verifyNewPhoneNumberShouldFailWhenUserDoesNotExist() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.verifyNewPhoneNumber(USER_ID, OTP_CODE)
        );

        verifyNoInteractions(otpVerificationService);
    }

    @Test
    void verifyNewPhoneNumberShouldFailWhenNoPendingRequestExists() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(phoneChangeRequestRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> phoneChangeService.verifyNewPhoneNumber(USER_ID, OTP_CODE)
        );

        verifyNoInteractions(otpVerificationService);
    }

    @Test
    void verifyNewPhoneNumberShouldFailWhenOtpIsInvalid() {

        PhoneChangeRequest request = createPendingRequest();

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(phoneChangeRequestRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of(request));

        when(otpVerificationService.verifyOtp(
                any(OtpVerificationRequestDto.class)))
                .thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.verifyNewPhoneNumber(USER_ID, OTP_CODE)
        );

        assertFalse(request.getNewPhoneVerified());

        verify(phoneChangeRequestRepository, never())
                .save(any(PhoneChangeRequest.class));
    }

    @Test
    void verifyNewPhoneNumberShouldSkipAlreadyVerifiedRequests() {

        PhoneChangeRequest request = createVerifiedRequest();

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(phoneChangeRequestRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of(request));

        assertThrows(
                IllegalStateException.class,
                () -> phoneChangeService.verifyNewPhoneNumber(USER_ID, OTP_CODE)
        );

        verifyNoInteractions(otpVerificationService);
    }

    // =====================================================
    // REVIEW PHONE CHANGE REQUEST
    // =====================================================

    @Test
    void reviewPhoneChangeRequestShouldApproveRequest() {

        PhoneChangeRequest request = createVerifiedRequest();

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(phoneChangeRequestRepository.findById(REQUEST_ID))
                .thenReturn(Optional.of(request));

        when(userRepository.existsByPhoneNumber(NEW_PHONE))
                .thenReturn(false);

        when(userRepository.save(user))
                .thenReturn(user);

        when(phoneChangeRequestRepository.save(request))
                .thenReturn(request);

        PhoneChangeResponseDto response =
                phoneChangeService.reviewPhoneChangeRequest(
                        ADMIN_ID,
                        REQUEST_ID,
                        true,
                        "Phone number verified and approved."
                );

        assertNotNull(response);
        assertEquals("APPROVED", response.status());
        assertEquals(NEW_PHONE, user.getPhoneNumber());

        verify(userRepository).save(user);
        verify(phoneChangeRequestRepository).save(request);
    }

    @Test
    void reviewPhoneChangeRequestShouldRejectRequest() {

        PhoneChangeRequest request = createPendingRequest();

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(phoneChangeRequestRepository.findById(REQUEST_ID))
                .thenReturn(Optional.of(request));

        when(phoneChangeRequestRepository.save(request))
                .thenReturn(request);

        PhoneChangeResponseDto response =
                phoneChangeService.reviewPhoneChangeRequest(
                        ADMIN_ID,
                        REQUEST_ID,
                        false,
                        "The request was rejected."
                );

        assertNotNull(response);
        assertEquals("REJECTED", response.status());
        assertEquals(OLD_PHONE, user.getPhoneNumber());

        verify(userRepository, never()).save(any(User.class));
        verify(phoneChangeRequestRepository).save(request);
    }

    @Test
    void reviewPhoneChangeRequestShouldFailForNonAdmin() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        assertThrows(
                SecurityException.class,
                () -> phoneChangeService.reviewPhoneChangeRequest(
                        USER_ID,
                        REQUEST_ID,
                        true,
                        "Approved"
                )
        );

        verify(phoneChangeRequestRepository, never()).findById(anyLong());
    }

    @Test
    void reviewPhoneChangeRequestShouldFailWhenAdminDoesNotExist() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.reviewPhoneChangeRequest(
                        ADMIN_ID,
                        REQUEST_ID,
                        true,
                        "Approved"
                )
        );
    }

    @Test
    void reviewPhoneChangeRequestShouldFailWhenRequestDoesNotExist() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(phoneChangeRequestRepository.findById(REQUEST_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.reviewPhoneChangeRequest(
                        ADMIN_ID,
                        REQUEST_ID,
                        true,
                        "Approved"
                )
        );
    }

    @Test
    void reviewPhoneChangeRequestShouldFailWhenNumberIsAlreadyRegistered() {

        PhoneChangeRequest request = createVerifiedRequest();

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(phoneChangeRequestRepository.findById(REQUEST_ID))
                .thenReturn(Optional.of(request));

        when(userRepository.existsByPhoneNumber(NEW_PHONE))
                .thenReturn(true);

        assertThrows(
                IllegalStateException.class,
                () -> phoneChangeService.reviewPhoneChangeRequest(
                        ADMIN_ID,
                        REQUEST_ID,
                        true,
                        "Approved"
                )
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void reviewPhoneChangeRequestShouldFailWhenNewPhoneIsNotVerified() {

        PhoneChangeRequest request = createPendingRequest();

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(phoneChangeRequestRepository.findById(REQUEST_ID))
                .thenReturn(Optional.of(request));

        when(userRepository.existsByPhoneNumber(NEW_PHONE))
                .thenReturn(false);

        assertThrows(
                IllegalStateException.class,
                () -> phoneChangeService.reviewPhoneChangeRequest(
                        ADMIN_ID,
                        REQUEST_ID,
                        true,
                        "Approved"
                )
        );

        verify(userRepository, never()).save(any(User.class));
    }

    // =====================================================
    // GET REQUEST BY ID
    // =====================================================

    @Test
    void getRequestByIdShouldSucceed() {

        PhoneChangeRequest request = createPendingRequest();

        when(phoneChangeRequestRepository.findById(REQUEST_ID))
                .thenReturn(Optional.of(request));

        PhoneChangeResponseDto response =
                phoneChangeService.getRequestById(REQUEST_ID);

        assertNotNull(response);
        assertEquals(NEW_PHONE, response.newPhoneNumber());
        assertEquals("PENDING", response.status());
    }

    @Test
    void getRequestByIdShouldFailWhenRequestDoesNotExist() {

        when(phoneChangeRequestRepository.findById(REQUEST_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.getRequestById(REQUEST_ID)
        );
    }

    // =====================================================
    // GET REQUESTS BY USER
    // =====================================================

    @Test
    void getRequestsByUserShouldSucceed() {

        PhoneChangeRequest request = createPendingRequest();

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(phoneChangeRequestRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of(request));

        List<PhoneChangeResponseDto> responses =
                phoneChangeService.getRequestsByUser(USER_ID);

        assertEquals(1, responses.size());
        assertEquals(NEW_PHONE, responses.get(0).newPhoneNumber());
    }

    @Test
    void getRequestsByUserShouldReturnEmptyListWhenNoRequestsExist() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(user));

        when(phoneChangeRequestRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of());

        List<PhoneChangeResponseDto> responses =
                phoneChangeService.getRequestsByUser(USER_ID);

        assertNotNull(responses);
        assertTrue(responses.isEmpty());
    }

    @Test
    void getRequestsByUserShouldFailWhenUserDoesNotExist() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> phoneChangeService.getRequestsByUser(USER_ID)
        );
    }

    // =====================================================
    // GET REQUESTS BY STATUS
    // =====================================================

    @Test
    void getRequestsByStatusShouldSucceed() {

        PhoneChangeRequest request = createPendingRequest();

        when(phoneChangeRequestRepository.findByStatus("PENDING"))
                .thenReturn(List.of(request));

        List<PhoneChangeResponseDto> responses =
                phoneChangeService.getRequestsByStatus("PENDING");

        assertEquals(1, responses.size());
        assertEquals("PENDING", responses.get(0).status());
    }

    @Test
    void getRequestsByStatusShouldReturnEmptyListWhenNoRequestsExist() {

        when(phoneChangeRequestRepository.findByStatus("REJECTED"))
                .thenReturn(List.of());

        List<PhoneChangeResponseDto> responses =
                phoneChangeService.getRequestsByStatus("REJECTED");

        assertNotNull(responses);
        assertTrue(responses.isEmpty());
    }
}
