package com.example.individualsapi.service.impl;

import com.example.individuals.dto.*;
import com.example.individualsapi.enumeration.TransactionType;
import com.example.individualsapi.exception.AccessDeniedException;
import com.example.individualsapi.exception.BadRequestException;
import com.example.individualsapi.exception.Services;
import com.example.individualsapi.mapper.TransactionMapper;
import com.example.individualsapi.service.CurrencyRateService;
import com.example.individualsapi.service.TransactionService;
import com.example.individualsapi.service.WalletService;
import com.example.transaction.api.TransactionApiClient;
import com.example.transaction.dto.PatchTransactionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.tracing.annotation.NewSpan;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Getter
@Service
@RequiredArgsConstructor
public class TransactionServiceImpl extends AbstractFeignClientService implements TransactionService {

    private final TransactionApiClient transactionApiClient;
    private final WalletService walletService;
    private final CurrencyRateService currencyRateService;
    private final TransactionMapper transactionMapper;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    private final Services service = Services.TRANSACTION_SERVICE;

    @Override
    @NewSpan("transaction_service.transaction_init")
    @PreAuthorize("hasAuthority('transaction_service_wr') || principal.claims['individual_id'] != null")
    public Mono<TransactionInitResponse> transactionInit(TransactionInitRequest request, UUID userId) {
        TransactionType transactionType = TransactionType.valueOf(request.getType());
        return switch (transactionType) {
            case TransactionType.TRANSFER -> Mono.just(request)
                    .cast(TransferInitRequest.class)
                    .flatMap(transferInitRequest -> transferInit(transferInitRequest, userId))
                    .map(transactionMapper::transactionInitResponse);

            case TransactionType.WITHDRAWAL -> Mono.just(request)
                    .cast(WithdrawalInitRequest.class)
                    .map(withdrawalInitRequest -> transactionMapper.withdrawalInit(withdrawalInitRequest, userId))
                    .map(withdrawal -> executeRequest(() -> transactionApiClient.transactionInit(withdrawal)))
                    .map(transactionMapper::transactionInitResponse);

            case TransactionType.DEPOSIT -> Mono.just(request)
                    .cast(DepositInitRequest.class)
                    .map(depositInitRequest -> transactionMapper.depositInit(depositInitRequest, userId))
                    .map(deposit -> executeRequest(() -> transactionApiClient.transactionInit(deposit)))
                    .map(transactionMapper::transactionInitResponse);
        };
    }

    @Override
    @NewSpan("transaction_service.transaction_confirm")
    @PreAuthorize("hasAuthority('transaction_service_wr') || principal.claims['individual_id'] != null")
    public Mono<TransactionConfirmResponse> transactionConfirm(TransactionConfirmRequest request, UUID userId) {
        TransactionType transactionType = TransactionType.valueOf(request.getType());
        return switch (transactionType) {
            case TransactionType.TRANSFER -> Mono.just(request)
                    .cast(TransferConfirmRequest.class)
                    .flatMap(transferConfirmRequest -> transferConfirm(transferConfirmRequest, userId))
                    .map(transactionMapper::transactionConfirmResponse);

            case TransactionType.WITHDRAWAL -> Mono.just(request)
                    .cast(WithdrawalConfirmRequest.class)
                    .map(withdrawalConfirmRequest -> transactionMapper.withdrawalConfirm(withdrawalConfirmRequest, userId))
                    .map(withdrawal -> executeRequest(() -> transactionApiClient.transactionConfirm(withdrawal)))
                    .map(transactionMapper::transactionConfirmResponse);

            case TransactionType.DEPOSIT -> Mono.just(request)
                    .cast(DepositConfirmRequest.class)
                    .map(depositConfirmRequest -> transactionMapper.depositConfirm(depositConfirmRequest, userId))
                    .map(deposit -> executeRequest(() -> transactionApiClient.transactionConfirm(deposit)))
                    .map(transactionMapper::transactionConfirmResponse);
        };
    }

    @Override
    @NewSpan("transaction_service.transaction_success")
    public Mono<Void> success(UUID internalTransactionId, String externalTransactionId, UUID userId) {
        PatchTransactionRequest request = new PatchTransactionRequest();
        request.setExternalTransactionId(externalTransactionId);
        request.setUserUid(userId);
        request.setStatus(PatchTransactionRequest.StatusEnum.SUCCESS);
        return Mono.justOrEmpty(executeRequest(() -> transactionApiClient.updateTransactionStatus(internalTransactionId, request)));
    }

    @Override
    @NewSpan("transaction_service.transaction_failed")
    public Mono<Void> failed(UUID internalTransactionId, String externalTransactionId, UUID userId) {
        PatchTransactionRequest request = new PatchTransactionRequest();
        request.setUserUid(userId);
        request.setExternalTransactionId(externalTransactionId);
        request.setStatus(PatchTransactionRequest.StatusEnum.FAILED);
        return Mono.justOrEmpty(executeRequest(() -> transactionApiClient.updateTransactionStatus(internalTransactionId, request)));
    }

    @Override
    @NewSpan("transaction_service.findBy")
    @PreAuthorize("hasAuthority('transaction_service_wr') || principal.claims['individual_id'] != null")
    public Flux<TransactionStatusResponse> findBy(TransactionFilterRequest request) {
        com.example.transaction.dto.TransactionFilterRequest filter = transactionMapper.transactionFilterRequest(request);
        return Flux.fromIterable(executeRequest(() -> transactionApiClient.getTransactionsByFilter(filter)))
                .map(transactionMapper::transactionStatusResponse);
    }

    @Override
    @NewSpan("transaction_service.findById")
    @PreAuthorize("hasAuthority('transaction_service_wr') || principal.claims['individual_id'] != null")
    public Mono<TransactionStatusResponse> findByIdAndUserId(UUID transactionId, UUID userId) {
        return Mono.just(executeRequest(() -> transactionApiClient.getTransactionsStatus(transactionId, userId)))
                .map(transactionMapper::transactionStatusResponse);
    }

    private Mono<com.example.transaction.dto.TransactionInitResponse> transferInit(TransferInitRequest request, UUID userUid) {
        UUID walletUid = request.getWalletUid();
        UUID targetWalletUid = request.getTargetWalletUid();

        return getRate(walletUid, targetWalletUid, userUid)
                .map(rate -> transactionMapper.transferInit(request, rate, userUid))
                .map(transferInitRequest -> executeRequest(() -> transactionApiClient.transactionInit(transferInitRequest)));
    }

    private Mono<com.example.transaction.dto.TransactionConfirmResponse> transferConfirm(TransferConfirmRequest request, UUID sourceUserId) {
        UUID walletUid = request.getWalletUid();
        UUID targetWalletUid = request.getTargetWalletUid();

        return getRate(walletUid, targetWalletUid, sourceUserId)
                .map(rate -> transactionMapper.transferConfirm(request, rate, sourceUserId))
                .map(transferConfirmRequest -> executeRequest(() -> transactionApiClient.transactionConfirm(transferConfirmRequest)));
    }

    private Mono<BigDecimal> getRate(UUID sourceWalletUid, UUID targetWalletUid, UUID sourceUserId) {
        Mono<WalletResponse> sourceWalletMono = walletService.getById(sourceWalletUid);
        Mono<WalletResponse> targetWalletMono = walletService.getById(targetWalletUid);

        return Mono.zip(sourceWalletMono, targetWalletMono)
                .publishOn(Schedulers.boundedElastic())
                .flatMap(tuple -> {
                    if (!sourceUserId.equals(tuple.getT1().getUserUid())) {
                        throw new AccessDeniedException(Services.INDIVIDUALS_API, HttpStatus.FORBIDDEN.value());
                    }
                    String sourceCode = extractCurrencyCode(tuple.getT1());
                    String destinationCode = extractCurrencyCode(tuple.getT2());

                    return currencyRateService.getRate(sourceCode, destinationCode, ZonedDateTime.now(clock));
                });
    }

    private String extractCurrencyCode(WalletResponse response) {
        return Optional.ofNullable(response)
                .map(WalletResponse::getType)
                .map(WalletTypeResponse::getCurrencyCode)
                .orElseThrow(() -> new BadRequestException("Cannot extract currency code from response: " + response));
    }
}


