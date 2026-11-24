package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.User.UserProfileUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    private static final String FULL_NAME = "John Mbarga";
    private static final String PHONE = "+237690123456";
    private static final String EMAIL = "john@example.com";
    private static final String PASSWORD_HASH =
            "$2a$10$exampleBcryptHashForTestingOnly";

    private User user;

    @BeforeEach
    void setUp() {
        user = User.createAfterPhoneVerification(
                FULL_NAME,
                PHONE,
                EMAIL
        );
    }

    // ---------------------------------------------------------
    // REGISTER VERIFIED USER
    // ---------------------------------------------------------

    @Test
    void shouldRegisterVerifiedUserSuccessfully() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponseDto response = userService.registerVerifiedUser(
                FULL_NAME,
                PHONE,
                EMAIL,
                PASSWORD_HASH
        );

        assertNotNull(response);
        assertEquals(FULL_NAME, response.fullName());
        assertEquals(PHONE, response.phoneNumber());
        assertEquals(EMAIL, response.email());

        verify(userRepository).existsByPhoneNumber(PHONE);
        verify(userRepository).existsByEmailIgnoreCase(EMAIL);
        verify(userRepository).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenPhoneNumberAlreadyExists() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(true);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> userService.registerVerifiedUser(
                        FULL_NAME,
                        PHONE,
                        EMAIL,
                        PASSWORD_HASH
                )
        );

        assertEquals(
                "An account already exists with this phone number.",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenEmailAlreadyExists() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(true);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> userService.registerVerifiedUser(
                        FULL_NAME,
                        PHONE,
                        EMAIL,
                        PASSWORD_HASH
                )
        );

        assertEquals(
                "An account already exists with this email address.",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenPasswordHashIsNull() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(false);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> userService.registerVerifiedUser(
                        FULL_NAME,
                        PHONE,
                        EMAIL,
                        null
                )
        );

        assertEquals(
                "A valid password hash is required.",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenPasswordHashIsBlank() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.registerVerifiedUser(
                        FULL_NAME,
                        PHONE,
                        EMAIL,
                        " "
                )
        );

        verify(userRepository, never()).save(any(User.class));
    }

    // ---------------------------------------------------------
    // GET USER BY ID
    // ---------------------------------------------------------

    @Test
    void shouldGetUserByIdSuccessfully() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        UserResponseDto response = userService.getUserById(1L);

        assertNotNull(response);
        assertEquals(FULL_NAME, response.fullName());
        assertEquals(PHONE, response.phoneNumber());
        assertEquals(EMAIL, response.email());

        verify(userRepository).findById(1L);
    }

    @Test
    void shouldThrowExceptionWhenUserIdDoesNotExist() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> userService.getUserById(99L)
        );

        assertEquals(
                "User not found with ID: 99",
                exception.getMessage()
        );
    }

    // ---------------------------------------------------------
    // GET USER BY PHONE NUMBER
    // ---------------------------------------------------------

    @Test
    void shouldGetUserByPhoneNumberSuccessfully() {

        when(userRepository.findByPhoneNumber(PHONE))
                .thenReturn(Optional.of(user));

        UserResponseDto response =
                userService.getUserByPhoneNumber(PHONE);

        assertNotNull(response);
        assertEquals(FULL_NAME, response.fullName());
        assertEquals(PHONE, response.phoneNumber());

        verify(userRepository).findByPhoneNumber(PHONE);
    }

    @Test
    void shouldThrowExceptionWhenPhoneNumberDoesNotExist() {

        when(userRepository.findByPhoneNumber(PHONE))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> userService.getUserByPhoneNumber(PHONE)
        );

        assertEquals(
                "User not found with phone number: " + PHONE,
                exception.getMessage()
        );
    }

    // ---------------------------------------------------------
    // GET ALL USERS
    // ---------------------------------------------------------

    @Test
    void shouldGetAllUsersSuccessfully() {

        User secondUser = User.createAfterPhoneVerification(
                "Jane Doe",
                "+237677123456",
                "jane@example.com"
        );

        when(userRepository.findAll())
                .thenReturn(List.of(user, secondUser));

        List<UserResponseDto> responses = userService.getAllUsers();

        assertNotNull(responses);
        assertEquals(2, responses.size());
        assertEquals(FULL_NAME, responses.get(0).fullName());
        assertEquals("Jane Doe", responses.get(1).fullName());

        verify(userRepository).findAll();
    }

    @Test
    void shouldReturnEmptyListWhenThereAreNoUsers() {

        when(userRepository.findAll())
                .thenReturn(List.of());

        List<UserResponseDto> responses = userService.getAllUsers();

        assertNotNull(responses);
        assertTrue(responses.isEmpty());

        verify(userRepository).findAll();
    }

    // ---------------------------------------------------------
    // UPDATE PROFILE
    // ---------------------------------------------------------

    @Test
    void shouldUpdateProfileSuccessfully() {

        UserProfileUpdateRequestDto request =
                new UserProfileUpdateRequestDto(
                        "John Updated",
                        "john.updated@example.com",
                        "https://example.com/profile.jpg"
                );

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponseDto response =
                userService.updateProfile(1L, request);

        assertNotNull(response);
        assertEquals("John Updated", response.fullName());
        assertEquals("john.updated@example.com", response.email());

        verify(userRepository).findById(1L);
        verify(userRepository).save(user);
    }

    @Test
    void shouldThrowExceptionWhenUpdatingNonexistentUser() {

        UserProfileUpdateRequestDto request =
                new UserProfileUpdateRequestDto(
                        "John Updated",
                        "john.updated@example.com",
                        "https://example.com/profile.jpg"
                );

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.updateProfile(99L, request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    // ---------------------------------------------------------
    // GOOGLE REGISTRATION
    // ---------------------------------------------------------

    @Test
    void shouldRegisterGoogleVerifiedUserSuccessfully() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponseDto response =
                userService.registerGoogleVerifiedUser(
                        FULL_NAME,
                        PHONE,
                        EMAIL,
                        "google-subject-123",
                        "https://example.com/google-photo.jpg"
                );

        assertNotNull(response);
        assertEquals(FULL_NAME, response.fullName());
        assertEquals(PHONE, response.phoneNumber());
        assertEquals(EMAIL, response.email());

        verify(userRepository).save(any(User.class));
    }

    @Test
    void shouldRejectGoogleRegistrationWhenPhoneAlreadyExists() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.registerGoogleVerifiedUser(
                        FULL_NAME,
                        PHONE,
                        EMAIL,
                        "google-subject-123",
                        "https://example.com/photo.jpg"
                )
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectGoogleRegistrationWhenEmailAlreadyExists() {

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.registerGoogleVerifiedUser(
                        FULL_NAME,
                        PHONE,
                        EMAIL,
                        "google-subject-123",
                        "https://example.com/photo.jpg"
                )
        );

        verify(userRepository, never()).save(any(User.class));
    }
}
