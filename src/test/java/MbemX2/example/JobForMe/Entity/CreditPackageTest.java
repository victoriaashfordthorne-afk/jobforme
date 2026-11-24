package MbemX2.example.JobForMe.Entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The description is stored in a NOT NULL column, so the entity itself refuses a missing or
 * blank description, whatever the caller.
 */
class CreditPackageTest {

    private static final BigDecimal PRICE = new BigDecimal("2000.00");

    private static CreditPackage validPackage() {
        return CreditPackage.create("Starter Package", "Ten credits.", 10, PRICE);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t"})
    void createShouldRejectMissingOrBlankDescription(String description) {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> CreditPackage.create("Starter Package", description, 10, PRICE)
        );

        assertEquals("Package description is required.", exception.getMessage());
    }

    @Test
    void createShouldAcceptAndTrimValidDescription() {

        CreditPackage creditPackage =
                CreditPackage.create("Starter Package", "  Ten credits.  ", 10, PRICE);

        assertEquals("Ten credits.", creditPackage.getDescription());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t"})
    void updateShouldRejectMissingOrBlankDescriptionAndKeepExistingValue(String description) {

        CreditPackage creditPackage = validPackage();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> creditPackage.update("Starter Package", description, 10, PRICE, true)
        );

        assertEquals("Package description is required.", exception.getMessage());
        assertEquals("Ten credits.", creditPackage.getDescription());
    }

    @Test
    void updateShouldAcceptAndTrimValidDescription() {

        CreditPackage creditPackage = validPackage();

        creditPackage.update("Starter Package", "  Twenty credits.  ", 20, PRICE, true);

        assertEquals("Twenty credits.", creditPackage.getDescription());
    }
}
