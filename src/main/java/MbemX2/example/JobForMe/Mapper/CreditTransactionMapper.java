package MbemX2.example.JobForMe.Mapper;




import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;

import MbemX2.example.JobForMe.Entity.CreditTransaction;

public class CreditTransactionMapper {

    private CreditTransactionMapper() {
    }

    public static CreditTransactionResponseDto toResponseDto(
            CreditTransaction transaction) {

        if (transaction == null) {
            return null;
        }

        return new CreditTransactionResponseDto(
                transaction.getId(),
                transaction.getTransactionType(),
                transaction.getCreditAmount(),
                transaction.getBalanceAfter(),
                transaction.getDescription(),
                transaction.getCreatedAt()
        );
    }
}

