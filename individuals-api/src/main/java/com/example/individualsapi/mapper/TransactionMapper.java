package com.example.individualsapi.mapper;

import com.example.individuals.dto.TransactionStatusResponse;
import com.example.transaction.dto.*;
import org.mapstruct.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Mapper(componentModel = "spring", subclassExhaustiveStrategy = SubclassExhaustiveStrategy.RUNTIME_EXCEPTION)
public interface TransactionMapper {

    @Mapping(source = "amount", target = "amount", qualifiedByName = "scale")
    @Mapping(source = "fee", target = "fee", qualifiedByName = "scale")
    com.example.individuals.dto.TransactionInitResponse transactionInitResponse(TransactionInitResponse response);

    @Mapping(source = "amount", target = "amount", qualifiedByName = "scale")
    @Mapping(source = "fee", target = "fee", qualifiedByName = "scale")
    com.example.individuals.dto.TransactionConfirmResponse transactionConfirmResponse(TransactionConfirmResponse response);

    TransactionStatusResponse transactionStatusResponse(com.example.transaction.dto.TransactionStatusResponse response);

    TransactionFilterRequest transactionFilterRequest(com.example.individuals.dto.TransactionFilterRequest request);

    @Mapping(source = "userUid", target = "userUid")
    DepositInitRequest depositInit(com.example.individuals.dto.DepositInitRequest request, UUID userUid);

    @Mapping(source = "userUid", target = "userUid")
    @Mapping(target = "rate", source = "rate")
    TransferInitRequest transferInit(com.example.individuals.dto.TransferInitRequest request, BigDecimal rate, UUID userUid);

    @Mapping(source = "userUid", target = "userUid")
    WithdrawalInitRequest withdrawalInit(com.example.individuals.dto.WithdrawalInitRequest request, UUID userUid);

    @Mapping(source = "userUid", target = "userUid")
    DepositConfirmRequest depositConfirm(com.example.individuals.dto.DepositConfirmRequest request, UUID userUid);

    @Mapping(source = "userUid", target = "userUid")
    @Mapping(target = "rate", source = "rate")
    TransferConfirmRequest transferConfirm(com.example.individuals.dto.TransferConfirmRequest request, BigDecimal rate, UUID userUid);

    @Mapping(source = "userUid", target = "userUid")
    WithdrawalConfirmRequest withdrawalConfirm(com.example.individuals.dto.WithdrawalConfirmRequest request, UUID userUid);

    @Named("scale")
    default BigDecimal scale(BigDecimal value) {
        if (value == null) return null;
        return value.setScale(2, RoundingMode.HALF_EVEN);
    }
}
