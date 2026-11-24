package MbemX2.example.JobForMe.integration.credit;



import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;
import MbemX2.example.JobForMe.Dto.CreditDto.CreditPackageRequestDto;
import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Service.CreditPackageService;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CreditPackageServiceIntegrationTest {

    @Autowired
    private CreditPackageService creditPackageService;

    @Autowired
    private CreditPackageRepository creditPackageRepository;

    private CreditPackage activePackage;
    private CreditPackage inactivePackage;

    @BeforeEach
    void setUp() {
        activePackage = creditPackageRepository.save(
                CreditPackage.create(
                        "Starter Package",
                        "A package containing 5 credits.",
                        5,
                        new BigDecimal("1000.00")
                )
        );

        inactivePackage = CreditPackage.create(
                "Premium Package",
                "A package containing 20 credits.",
                20,
                new BigDecimal("5000.00")
        );

        inactivePackage.deactivate();

        inactivePackage = creditPackageRepository.save(inactivePackage);
    }

    @Test
    void createPackage_shouldCreateAndPersistPackage() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Professional Package",
                "A package containing 50 credits.",
                50,
                new BigDecimal("10000.00"),
                true
        );

        CreditPackageResponseDto response =
                creditPackageService.createPackage(request);

        assertNotNull(response);
        assertNotNull(response.id());
        assertEquals("Professional Package", response.name());
        assertEquals("A package containing 50 credits.", response.description());
        assertEquals(50, response.creditQuantity());
        assertEquals(new BigDecimal("10000.00"), response.price());
        assertTrue(response.active());
        assertNotNull(response.createdAt());

        CreditPackage savedPackage = creditPackageRepository
                .findById(response.id())
                .orElseThrow();

        assertEquals(response.name(), savedPackage.getName());
        assertEquals(response.creditQuantity(), savedPackage.getCreditQuantity());
    }

    @Test
    void createPackage_shouldCreateInactivePackageWhenActiveIsFalse() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Unavailable Package",
                "A package that is initially unavailable.",
                10,
                new BigDecimal("3000.00"),
                false
        );

        CreditPackageResponseDto response =
                creditPackageService.createPackage(request);

        assertNotNull(response);
        assertFalse(response.active());

        CreditPackage savedPackage = creditPackageRepository
                .findById(response.id())
                .orElseThrow();

        assertFalse(savedPackage.getActive());
    }

    @Test
    void createPackage_shouldRejectBlankName() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "   ",
                "Description",
                10,
                new BigDecimal("2000.00"),
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );
    }

    @Test
    void createPackage_shouldRejectInvalidCreditQuantity() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Invalid Package",
                "Description",
                0,
                new BigDecimal("2000.00"),
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );
    }

    @Test
    void createPackage_shouldRejectInvalidPrice() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Invalid Package",
                "Description",
                10,
                BigDecimal.ZERO,
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );
    }

    @Test
    void updatePackage_shouldUpdateExistingPackage() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Updated Starter Package",
                "Updated description.",
                15,
                new BigDecimal("2500.00"),
                true
        );

        CreditPackageResponseDto response =
                creditPackageService.updatePackage(activePackage.getId(), request);

        assertNotNull(response);
        assertEquals(activePackage.getId(), response.id());
        assertEquals("Updated Starter Package", response.name());
        assertEquals("Updated description.", response.description());
        assertEquals(15, response.creditQuantity());
        assertEquals(new BigDecimal("2500.00"), response.price());
        assertTrue(response.active());
    }

    @Test
    void updatePackage_shouldDeactivatePackageWhenActiveIsFalse() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Updated Package",
                "Updated description.",
                10,
                new BigDecimal("3000.00"),
                false
        );

        CreditPackageResponseDto response =
                creditPackageService.updatePackage(activePackage.getId(), request);

        assertFalse(response.active());
    }

    @Test
    void updatePackage_shouldRejectInvalidCreditQuantity() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Updated Package",
                "Description",
                -5,
                new BigDecimal("2000.00"),
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.updatePackage(
                        activePackage.getId(),
                        request
                )
        );
    }

    @Test
    void updatePackage_shouldThrowExceptionWhenPackageDoesNotExist() {
        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "New Package",
                "Description",
                10,
                new BigDecimal("2000.00"),
                true
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.updatePackage(999999L, request)
        );
    }

    @Test
    void getPackageById_shouldReturnExistingPackage() {
        CreditPackageResponseDto response =
                creditPackageService.getPackageById(activePackage.getId());

        assertNotNull(response);
        assertEquals(activePackage.getId(), response.id());
        assertEquals("Starter Package", response.name());
        assertEquals(5, response.creditQuantity());
        assertEquals(new BigDecimal("1000.00"), response.price());
        assertTrue(response.active());
    }

    @Test
    void getPackageById_shouldThrowExceptionWhenPackageDoesNotExist() {
        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.getPackageById(999999L)
        );
    }

    @Test
    void getAllPackages_shouldReturnAllPackages() {
        List<CreditPackageResponseDto> packages =
                creditPackageService.getAllPackages();

        assertEquals(2, packages.size());
    }

    @Test
    void getActivePackages_shouldReturnOnlyActivePackages() {
        List<CreditPackageResponseDto> packages =
                creditPackageService.getActivePackages();

        assertEquals(1, packages.size());
        assertTrue(packages.get(0).active());
        assertEquals("Starter Package", packages.get(0).name());
    }

    @Test
    void getActivePackages_shouldReturnPackagesOrderedByPriceAscending() {
        creditPackageRepository.save(
                CreditPackage.create(
                        "Standard Package",
                        "A package containing 10 credits.",
                        10,
                        new BigDecimal("3000.00")
                )
        );

        List<CreditPackageResponseDto> packages =
                creditPackageService.getActivePackages();

        assertEquals(2, packages.size());

        assertTrue(
                packages.get(0).price().compareTo(packages.get(1).price()) < 0
        );
    }

    @Test
    void activatePackage_shouldActivateInactivePackage() {
        CreditPackageResponseDto response =
                creditPackageService.activatePackage(inactivePackage.getId());

        assertTrue(response.active());

        CreditPackage savedPackage = creditPackageRepository
                .findById(inactivePackage.getId())
                .orElseThrow();

        assertTrue(savedPackage.getActive());
    }

    @Test
    void activatePackage_shouldThrowExceptionWhenPackageDoesNotExist() {
        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.activatePackage(999999L)
        );
    }

    @Test
    void deactivatePackage_shouldDeactivateActivePackage() {
        CreditPackageResponseDto response =
                creditPackageService.deactivatePackage(activePackage.getId());

        assertFalse(response.active());

        CreditPackage savedPackage = creditPackageRepository
                .findById(activePackage.getId())
                .orElseThrow();

        assertFalse(savedPackage.getActive());
    }

    @Test
    void deactivatePackage_shouldThrowExceptionWhenPackageDoesNotExist() {
        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.deactivatePackage(999999L)
        );
    }
}
