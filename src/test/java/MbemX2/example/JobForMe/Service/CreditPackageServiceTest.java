package MbemX2.example.JobForMe.Service;



import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;
import MbemX2.example.JobForMe.Dto.CreditDto.CreditPackageRequestDto;
import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreditPackageServiceTest {

    @Mock
    private CreditPackageRepository creditPackageRepository;

    @InjectMocks
    private CreditPackageService creditPackageService;

    private final Long packageId = 1L;

    // ----------------------------------------------------
    // Helper methods
    // ----------------------------------------------------

    private CreditPackageRequestDto createRequest(Boolean active) {

        return new CreditPackageRequestDto(
                "Starter Package",
                "A package containing 20 credits.",
                20,
                new BigDecimal("5000.00"),
                active
        );
    }

    private CreditPackage createPackage(Boolean active) {

        CreditPackage creditPackage = CreditPackage.create(
                "Starter Package",
                "A package containing 20 credits.",
                20,
                new BigDecimal("5000.00")
        );

        if (Boolean.FALSE.equals(active)) {
            creditPackage.deactivate();
        }

        ReflectionTestUtils.setField(
                creditPackage,
                "id",
                packageId
        );

        return creditPackage;
    }

    private void mockSave() {

        when(creditPackageRepository.save(any(CreditPackage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ----------------------------------------------------
    // createPackage() tests
    // ----------------------------------------------------

    @Test
    void createPackage_shouldCreateActivePackageSuccessfully() {

        CreditPackageRequestDto request = createRequest(true);

        mockSave();

        CreditPackageResponseDto response =
                creditPackageService.createPackage(request);

        assertNotNull(response);

        assertEquals("Starter Package", response.name());
        assertEquals(20, response.creditQuantity());
        assertEquals(new BigDecimal("5000.00"), response.price());
        assertTrue(response.active());

        verify(creditPackageRepository).save(any(CreditPackage.class));
    }

    @Test
    void createPackage_shouldCreateInactivePackage() {

        CreditPackageRequestDto request = createRequest(false);

        mockSave();

        CreditPackageResponseDto response =
                creditPackageService.createPackage(request);

        assertNotNull(response);
        assertFalse(response.active());

        verify(creditPackageRepository).save(any(CreditPackage.class));
    }

    @Test
    void createPackage_shouldThrowExceptionWhenNameIsBlank() {

        CreditPackageRequestDto request = new CreditPackageRequestDto(
                " ",
                "Description",
                20,
                new BigDecimal("5000.00"),
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    @Test
    void createPackage_shouldThrowExceptionWhenDescriptionIsMissing() {

        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Starter Package",
                null,
                20,
                new BigDecimal("5000.00"),
                true
        );

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );

        assertEquals("Package description is required.", exception.getMessage());

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    @Test
    void createPackage_shouldThrowExceptionWhenDescriptionIsBlank() {

        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Starter Package",
                "   ",
                20,
                new BigDecimal("5000.00"),
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    @Test
    void createPackage_shouldStoreValidDescription() {

        mockSave();

        CreditPackageResponseDto response =
                creditPackageService.createPackage(createRequest(true));

        assertEquals("A package containing 20 credits.", response.description());
    }

    @Test
    void updatePackage_shouldThrowExceptionWhenDescriptionIsBlankAndNotSave() {

        CreditPackage existing = createPackage(true);

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.of(existing));

        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Starter Package",
                " ",
                20,
                new BigDecimal("5000.00"),
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.updatePackage(packageId, request)
        );

        assertEquals("A package containing 20 credits.", existing.getDescription());

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    @Test
    void createPackage_shouldThrowExceptionWhenCreditQuantityIsInvalid() {

        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Starter Package",
                "Description",
                0,
                new BigDecimal("5000.00"),
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    @Test
    void createPackage_shouldThrowExceptionWhenPriceIsInvalid() {

        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Starter Package",
                "Description",
                20,
                BigDecimal.ZERO,
                true
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> creditPackageService.createPackage(request)
        );

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    // ----------------------------------------------------
    // updatePackage() tests
    // ----------------------------------------------------

    @Test
    void updatePackage_shouldUpdatePackageSuccessfully() {

        CreditPackage creditPackage = createPackage(true);

        CreditPackageRequestDto request = new CreditPackageRequestDto(
                "Premium Package",
                "A premium package containing 50 credits.",
                50,
                new BigDecimal("10000.00"),
                true
        );

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.of(creditPackage));

        mockSave();

        CreditPackageResponseDto response =
                creditPackageService.updatePackage(packageId, request);

        assertNotNull(response);
        assertEquals("Premium Package", response.name());
        assertEquals(50, response.creditQuantity());
        assertEquals(new BigDecimal("10000.00"), response.price());
        assertTrue(response.active());

        verify(creditPackageRepository).save(creditPackage);
    }

    @Test
    void updatePackage_shouldThrowExceptionWhenPackageDoesNotExist() {

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.empty());

        CreditPackageRequestDto request = createRequest(true);

        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.updatePackage(packageId, request)
        );

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    // ----------------------------------------------------
    // getPackageById() tests
    // ----------------------------------------------------

    @Test
    void getPackageById_shouldReturnPackageSuccessfully() {

        CreditPackage creditPackage = createPackage(true);

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.of(creditPackage));

        CreditPackageResponseDto response =
                creditPackageService.getPackageById(packageId);

        assertNotNull(response);
        assertEquals(packageId, response.id());
        assertEquals("Starter Package", response.name());
        assertEquals(20, response.creditQuantity());
        assertTrue(response.active());

        verify(creditPackageRepository).findById(packageId);
    }

    @Test
    void getPackageById_shouldThrowExceptionWhenPackageDoesNotExist() {

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.getPackageById(packageId)
        );
    }

    // ----------------------------------------------------
    // getAllPackages() tests
    // ----------------------------------------------------

    @Test
    void getAllPackages_shouldReturnAllPackages() {

        CreditPackage firstPackage = createPackage(true);

        CreditPackage secondPackage = CreditPackage.create(
                "Premium Package",
                "A premium package.",
                50,
                new BigDecimal("10000.00")
        );

        when(creditPackageRepository.findAll())
                .thenReturn(List.of(firstPackage, secondPackage));

        List<CreditPackageResponseDto> response =
                creditPackageService.getAllPackages();

        assertNotNull(response);
        assertEquals(2, response.size());

        assertEquals("Starter Package", response.get(0).name());
        assertEquals("Premium Package", response.get(1).name());

        verify(creditPackageRepository).findAll();
    }

    @Test
    void getAllPackages_shouldReturnEmptyListWhenNoPackagesExist() {

        when(creditPackageRepository.findAll())
                .thenReturn(List.of());

        List<CreditPackageResponseDto> response =
                creditPackageService.getAllPackages();

        assertNotNull(response);
        assertTrue(response.isEmpty());
    }

    // ----------------------------------------------------
    // getActivePackages() tests
    // ----------------------------------------------------

    @Test
    void getActivePackages_shouldReturnOnlyActivePackages() {

        CreditPackage activePackage = createPackage(true);

        when(creditPackageRepository.findByActiveTrueOrderByPriceAsc())
                .thenReturn(List.of(activePackage));

        List<CreditPackageResponseDto> response =
                creditPackageService.getActivePackages();

        assertNotNull(response);
        assertEquals(1, response.size());
        assertTrue(response.get(0).active());

        verify(creditPackageRepository)
                .findByActiveTrueOrderByPriceAsc();
    }

    @Test
    void getActivePackages_shouldReturnEmptyListWhenNoActivePackagesExist() {

        when(creditPackageRepository.findByActiveTrueOrderByPriceAsc())
                .thenReturn(List.of());

        List<CreditPackageResponseDto> response =
                creditPackageService.getActivePackages();

        assertNotNull(response);
        assertTrue(response.isEmpty());
    }

    // ----------------------------------------------------
    // activatePackage() tests
    // ----------------------------------------------------

    @Test
    void activatePackage_shouldActivatePackageSuccessfully() {

        CreditPackage creditPackage = createPackage(false);

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.of(creditPackage));

        mockSave();

        CreditPackageResponseDto response =
                creditPackageService.activatePackage(packageId);

        assertNotNull(response);
        assertTrue(response.active());

        verify(creditPackageRepository).save(creditPackage);
    }

    @Test
    void activatePackage_shouldThrowExceptionWhenPackageDoesNotExist() {

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.activatePackage(packageId)
        );

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }

    // ----------------------------------------------------
    // deactivatePackage() tests
    // ----------------------------------------------------

    @Test
    void deactivatePackage_shouldDeactivatePackageSuccessfully() {

        CreditPackage creditPackage = createPackage(true);

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.of(creditPackage));

        mockSave();

        CreditPackageResponseDto response =
                creditPackageService.deactivatePackage(packageId);

        assertNotNull(response);
        assertFalse(response.active());

        verify(creditPackageRepository).save(creditPackage);
    }

    @Test
    void deactivatePackage_shouldThrowExceptionWhenPackageDoesNotExist() {

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditPackageService.deactivatePackage(packageId)
        );

        verify(creditPackageRepository, never())
                .save(any(CreditPackage.class));
    }
}