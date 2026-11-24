package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Controller.CreditPackageController;
import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;
import MbemX2.example.JobForMe.Dto.CreditDto.CreditPackageRequestDto;
import MbemX2.example.JobForMe.Service.CreditPackageService;
import MbemX2.example.JobForMe.exception.GlobalExceptionHandler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HTTP behaviour of the credit package endpoints for the description field, which the database
 * stores in a NOT NULL column. Role checks (ADMIN) are covered by the security configuration.
 */
@ExtendWith(MockitoExtension.class)
class CreditPackageControllerTest {

    @Mock
    private CreditPackageService creditPackageService;

    @InjectMocks
    private CreditPackageController creditPackageController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(creditPackageController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    private static String body(String descriptionJson) {
        return """
                {
                  "name": "Starter Package",
                  %s
                  "creditQuantity": 10,
                  "price": 2000,
                  "active": true
                }
                """.formatted(descriptionJson);
    }

    private static CreditPackageResponseDto response() {
        return new CreditPackageResponseDto(
                1L,
                "Starter Package",
                "Ten credits.",
                10,
                new BigDecimal("2000.00"),
                true,
                null
        );
    }

    @Test
    void createPackageShouldReturn400WhenDescriptionIsMissing() throws Exception {

        mockMvc.perform(post("/api/credit-packages")
                        .contentType(APPLICATION_JSON)
                        .content(body("")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.description")
                        .value("Package description is required."));

        verifyNoInteractions(creditPackageService);
    }

    @Test
    void createPackageShouldReturn400WhenDescriptionIsNull() throws Exception {

        mockMvc.perform(post("/api/credit-packages")
                        .contentType(APPLICATION_JSON)
                        .content(body("\"description\": null,")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.description")
                        .value("Package description is required."));

        verifyNoInteractions(creditPackageService);
    }

    @Test
    void createPackageShouldReturn400WhenDescriptionIsBlank() throws Exception {

        mockMvc.perform(post("/api/credit-packages")
                        .contentType(APPLICATION_JSON)
                        .content(body("\"description\": \"   \",")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.description")
                        .value("Package description is required."));

        verifyNoInteractions(creditPackageService);
    }

    @Test
    void createPackageShouldReturn201WhenDescriptionIsValid() throws Exception {

        when(creditPackageService.createPackage(any(CreditPackageRequestDto.class)))
                .thenReturn(response());

        mockMvc.perform(post("/api/credit-packages")
                        .contentType(APPLICATION_JSON)
                        .content(body("\"description\": \"Ten credits.\",")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Ten credits."));

        verify(creditPackageService).createPackage(any(CreditPackageRequestDto.class));
    }

    @Test
    void updatePackageShouldReturn400WhenDescriptionIsBlank() throws Exception {

        mockMvc.perform(put("/api/credit-packages/1")
                        .contentType(APPLICATION_JSON)
                        .content(body("\"description\": \"\",")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.description")
                        .value("Package description is required."));

        verifyNoInteractions(creditPackageService);
    }

    @Test
    void updatePackageShouldReturn200WhenDescriptionIsValid() throws Exception {

        when(creditPackageService.updatePackage(eq(1L), any(CreditPackageRequestDto.class)))
                .thenReturn(response());

        mockMvc.perform(put("/api/credit-packages/1")
                        .contentType(APPLICATION_JSON)
                        .content(body("\"description\": \"Ten credits.\",")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Ten credits."));
    }
}
