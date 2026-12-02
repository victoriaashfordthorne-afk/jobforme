
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.TransactionType;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreditServiceTest {

    @Mock
    private ProviderProfileRepository providerProfileRepository;

    @Mock
    private CreditTransactionRepository creditTransactionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private User user;

    @Mock
    private ProviderProfile providerProfile;

    @InjectMocks
    private CreditService creditService;

    private final Long userId = 1L;

    @BeforeEach
    void setUp() {
        // No shared stubbing.
        // Each test configures only the repository calls it needs.
    }

    // --------------------------------------------------
    // GET CREDIT BALANCE
    // --------------------------------------------------

    @Test
    void getCreditBalanceShouldReturnCurrentBalance() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(providerProfile));

        when(providerProfile.getCreditsBalance()).thenReturn(10);

        Integer result = creditService.getCreditBalance(userId);

        assertEquals(10, result);

        verify(userRepository).findById(userId);
        verify(providerProfileRepository).findByUser(user);
    }

    @Test
    void getCreditBalanceShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.getCreditBalance(userId)
        );

        verify(providerProfileRepository, never()).findByUser(any());
    }

    @Test
    void getCreditBalanceShouldThrowWhenProviderProfileDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.getCreditBalance(userId)
        );
    }

    // --------------------------------------------------
    // GET TRANSACTION HISTORY
    // --------------------------------------------------

    @Test
    void getTransactionHistoryShouldReturnMappedTransactions() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(providerProfile));

        LocalDateTime transactionDate = LocalDateTime.now();

        CreditTransaction transaction = CreditTransaction.create(
                providerProfile,
                TransactionType.INITIAL_BONUS,
                5,
                10,
                "Initial bonus"
        );

        ReflectionTestUtils.setField(transaction, "id", 1L);

        ReflectionTestUtils.setField(
                transaction,
                "createdAt",
                transactionDate
        );

        when(creditTransactionRepository
                .findByProviderProfileOrderByCreatedAtDesc(providerProfile))
                .thenReturn(List.of(transaction));

        List<CreditTransactionResponseDto> result =
                creditService.getTransactionHistory(userId);

        assertEquals(1, result.size());

        CreditTransactionResponseDto response = result.get(0);

        assertEquals(1L, response.id());
        assertEquals(TransactionType.INITIAL_BONUS, response.transactionType());
        assertEquals(5, response.creditAmount());
        assertEquals(10, response.balanceAfter());
        assertEquals("Initial bonus", response.description());
        assertEquals(transactionDate, response.createdAt());

        verify(creditTransactionRepository)
                .findByProviderProfileOrderByCreatedAtDesc(providerProfile);
    }

    @Test
    void getTransactionHistoryShouldReturnEmptyListWhenNoTransactionsExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(providerProfile));

        when(creditTransactionRepository
                .findByProviderProfileOrderByCreatedAtDesc(providerProfile))
                .thenReturn(List.of());

        List<CreditTransactionResponseDto> result =
                creditService.getTransactionHistory(userId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void getTransactionHistoryShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.getTransactionHistory(userId)
        );

        verify(creditTransactionRepository, never())
                .findByProviderProfileOrderByCreatedAtDesc(any());
    }

    // --------------------------------------------------
    // AWARD INITIAL BONUS
    // --------------------------------------------------

    @Test
    void awardInitialBonusShouldAddFiveCreditsAndSaveTransaction() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        // Step 4: the bonus takes the provider row lock like every other balance change.
        when(providerProfileRepository.findByUserForUpdate(user))
                .thenReturn(Optional.of(providerProfile));

        AtomicInteger balance = new AtomicInteger(0);

        when(providerProfile.getCreditsBalance())
                .thenAnswer(invocation -> balance.get());

        doAnswer(invocation -> {
            Integer amount = invocation.getArgument(0);
            balance.addAndGet(amount);
            return null;
        }).when(providerProfile).addCredits(5);

        when(creditTransactionRepository
                .existsByProviderProfileAndTransactionType(
                        providerProfile,
                        TransactionType.INITIAL_BONUS
                )).thenReturn(false);

        when(creditTransactionRepository.save(any(CreditTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(providerProfileRepository.save(providerProfile))
                .thenReturn(providerProfile);

        Integer result = creditService.awardInitialBonus(userId);

        assertEquals(5, result);
        assertEquals(5, balance.get());

        verify(providerProfile).addCredits(5);
        verify(creditTransactionRepository).save(any(CreditTransaction.class));
        verify(providerProfileRepository).save(providerProfile);

        ArgumentCaptor<CreditTransaction> captor =
                ArgumentCaptor.forClass(CreditTransaction.class);

        verify(creditTransactionRepository).save(captor.capture());

        CreditTransaction savedTransaction = captor.getValue();

        assertEquals(
                TransactionType.INITIAL_BONUS,
                savedTransaction.getTransactionType()
        );

        assertEquals(5, savedTransaction.getCreditAmount());
        assertEquals(5, savedTransaction.getBalanceAfter());

        assertEquals(
                "Five free credits awarded to a new service provider.",
                savedTransaction.getDescription()
        );
    }

    @Test
    void awardInitialBonusShouldNotAwardCreditsTwice() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUserForUpdate(user))
                .thenReturn(Optional.of(providerProfile));

        when(providerProfile.getCreditsBalance()).thenReturn(5);

        when(creditTransactionRepository
                .existsByProviderProfileAndTransactionType(
                        providerProfile,
                        TransactionType.INITIAL_BONUS
                )).thenReturn(true);

        Integer result = creditService.awardInitialBonus(userId);

        assertEquals(5, result);

        verify(providerProfile, never()).addCredits(anyInt());
        verify(creditTransactionRepository, never()).save(any());
        verify(providerProfileRepository, never()).save(any());
    }

    @Test
    void awardInitialBonusShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.awardInitialBonus(userId)
        );

        verify(creditTransactionRepository, never())
                .existsByProviderProfileAndTransactionType(any(), any());

        verify(creditTransactionRepository, never()).save(any());
    }

    @Test
    void awardInitialBonusShouldThrowWhenProviderProfileDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUserForUpdate(user))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.awardInitialBonus(userId)
        );

        verify(creditTransactionRepository, never()).save(any());
    }
}
