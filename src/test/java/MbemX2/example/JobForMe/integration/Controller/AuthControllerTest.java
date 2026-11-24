
package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Controller.AuthController;
import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpSendResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import MbemX2.example.JobForMe.Service.AuthenticationService;
import MbemX2.example.JobForMe.Service.OtpVerificationService;
import MbemX2.example.JobForMe.enums.OtpPurpose;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDateTime;
import java.util.Set;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private OtpVerificationService otpVerificationService;

    @InjectMocks
    private AuthController authController;

    private MockMvc mockMvc;

    private LocalValidatorFactoryBean validator;

    private AuthenticationResponseDto authenticationResponse;

    private OtpSendResponseDto otpSendResponse;

    @BeforeEach
    void setUp() {

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(authController)
                .setValidator(validator)
                .build();

        authenticationResponse = new AuthenticationResponseDto(
                "test-jwt-token",
                "Bearer",
                1800000L,
                1L,
                "John Mbarga",
                "+237690123456",
                "john@example.com",
                Set.of("USER")
        );

        otpSendResponse = new OtpSendResponseDto(
                true,
                "OTP sent successfully.",
                LocalDateTime.now().plusMinutes(1),
                LocalDateTime.now().plusMinutes(5)
        );
    }

    // ---------------------------------------------------------
    // REGISTRATION OTP
    // ---------------------------------------------------------

    @Test
    void sendRegistrationOtpShouldReturnOk() throws Exception {

        when(otpVerificationService.sendOtp(any()))
                .thenReturn(otpSendResponse);

        mockMvc.perform(post("/api/auth/register/send-otp")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber": "+237690123456",
                                  "otpPurpose": "LOGIN"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("OTP sent successfully."));

        verify(otpVerificationService).sendOtp(
                argThat(request ->
                        request.otpPurpose() == OtpPurpose.REGISTRATION
                                && request.phoneNumber()
                                .equals("+237690123456")
                )
        );
    }

    @Test
    void sendRegistrationOtpShouldRejectInvalidPhoneNumber()
            throws Exception {

        mockMvc.perform(post("/api/auth/register/send-otp")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber": "12345",
                                  "otpPurpose": "REGISTRATION"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(otpVerificationService);
    }

    // ---------------------------------------------------------
    // REGISTRATION WITH EMAIL AND PASSWORD
    // ---------------------------------------------------------

    @Test
    void registerShouldReturnCreated() throws Exception {

        when(authenticationService.register(
                anyString(),
                anyString(),
                anyString(),
                any(OtpVerificationRequestDto.class)
        )).thenReturn(authenticationResponse);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "John Mbarga",
                                  "email": "john@example.com",
                                  "password": "StrongPassword123!",
                                  "phoneNumber": "+237690123456",
                                  "otpCode": "482193"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken")
                        .value("test-jwt-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.userId").value(1));

        verify(authenticationService).register(
                eq("John Mbarga"),
                eq("john@example.com"),
                eq("StrongPassword123!"),
                argThat(request ->
                        request.phoneNumber().equals("+237690123456")
                                && request.otpCode().equals("482193")
                                && request.otpPurpose()
                                == OtpPurpose.REGISTRATION
                )
        );
    }

    @Test
    void registerShouldRejectInvalidRequest() throws Exception {

        mockMvc.perform(post("/api/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "",
                                  "email": "invalid-email",
                                  "password": "123",
                                  "phoneNumber": "12345",
                                  "otpCode": "123"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authenticationService);
    }

    // ---------------------------------------------------------
    // EMAIL AND PASSWORD LOGIN
    // ---------------------------------------------------------

    @Test
    void loginShouldReturnOk() throws Exception {

        when(authenticationService.login(
                anyString(),
                anyString()
        )).thenReturn(authenticationResponse);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "john@example.com",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken")
                        .value("test-jwt-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.fullName")
                        .value("John Mbarga"));

        verify(authenticationService).login(
                "john@example.com",
                "StrongPassword123!"
        );
    }

    @Test
    void loginShouldRejectInvalidRequest() throws Exception {

        mockMvc.perform(post("/api/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "invalid-email",
                                  "password": ""
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authenticationService);
    }

    // ---------------------------------------------------------
    // GOOGLE REGISTRATION
    // ---------------------------------------------------------

    @Test
    void completeGoogleRegistrationShouldReturnOk()
            throws Exception {

        when(authenticationService.completeGoogleRegistration(
                any(HttpServletRequest.class),
                any(OtpVerificationRequestDto.class)
        )).thenReturn(authenticationResponse);

        mockMvc.perform(post(
                        "/api/auth/google/complete-registration")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber": "+237690123456",
                                  "otpCode": "482193",
                                  "otpPurpose": "LOGIN"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken")
                        .value("test-jwt-token"));

        verify(authenticationService).completeGoogleRegistration(
                any(HttpServletRequest.class),
                argThat(request ->
                        request.phoneNumber().equals("+237690123456")
                                && request.otpCode().equals("482193")
                                && request.otpPurpose()
                                == OtpPurpose.REGISTRATION
                )
        );
    }

    @Test
    void completeGoogleRegistrationShouldRejectInvalidRequest()
            throws Exception {

        mockMvc.perform(post(
                        "/api/auth/google/complete-registration")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber": "invalid",
                                  "otpCode": "123",
                                  "otpPurpose": "REGISTRATION"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authenticationService);
    }
}
