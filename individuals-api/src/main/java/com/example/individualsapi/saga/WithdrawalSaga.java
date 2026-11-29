package com.example.individualsapi.saga;

import com.example.individuals.dto.TransactionConfirmResponse;
import com.example.individuals.dto.WithdrawalConfirmRequest;
import com.example.individualsapi.enumeration.PaymentStatus;
import com.example.individualsapi.enumeration.TransactionStatus;
import com.example.individualsapi.exception.AccessDeniedException;
import com.example.individualsapi.exception.ExternalServiceUnavailableException;
import com.example.individualsapi.exception.Services;
import com.example.individualsapi.service.PaymentService;
import com.example.individualsapi.service.TransactionService;
import com.example.individualsapi.service.WalletService;
import com.example.payment.dto.PaymentMethodFilter;
import com.example.payment.dto.PaymentMethodResponse;
import com.example.payment.dto.PaymentRequest;
import com.example.payment.dto.PaymentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class WithdrawalSaga {

    private final WalletService walletService;
    private final TransactionService transactionService;
    private final PaymentService paymentService;

    private static final String DEFAULT_COUNTRY_CODE = "RUS";

    public Mono<TransactionConfirmResponse> process(WithdrawalConfirmRequest request, UUID userId) {
        return findFirstSuitablePaymentMethodId(request.getWalletUid(), userId)
                .flatMap(methodId ->
                        transactionService.transactionConfirm(request, userId)
                                .flatMap(transactionResponse -> {
                                    UUID internalTransactionId = transactionResponse.getUid();
                                    PaymentRequest paymentRequest = paymentRequest(internalTransactionId, methodId, request.getAmount());
                                    return paymentService.createPayment(paymentRequest)
                                            .onErrorMap(ExternalServiceUnavailableException.class, ex -> {
                                                log.error("Payment Service returns error : {}", ex.getMessage());
                                                return ex;
                                            })
                                            .doOnError(_ -> transactionService.failed(internalTransactionId, null, userId))
                                            .flatMap(paymentResponse ->
                                                    updateTransaction(internalTransactionId, paymentResponse, userId)
                                                            .doOnSuccess(transactionResponse::setStatus)
                                            )
                                            .thenReturn(transactionResponse);
                                })
                );
    }


    private Mono<Integer> findFirstSuitablePaymentMethodId(UUID walletUid, UUID userId) {
        return walletService.getById(walletUid)
                .flatMap(walletResponse -> {
                    UUID walletUserId = walletResponse.getUserUid();
                    if (!userId.equals(walletUserId)) {
                        log.error("Кошелек принадлежит другому пользователю");
                        throw new AccessDeniedException(Services.INDIVIDUALS_API, HttpStatus.FORBIDDEN.value());
                    }
                    String currencyCode = walletResponse.getType().getCurrencyCode();
                    PaymentMethodFilter filter = withdrawal(currencyCode);
                    return paymentService.getMethods(filter).next();
                })
                .map(PaymentMethodResponse::getId);
    }

    private PaymentMethodFilter withdrawal(String currencyCode) {
        return new PaymentMethodFilter()
                .countryCode(DEFAULT_COUNTRY_CODE)
                .currencyCode(currencyCode)
                .type(PaymentMethodFilter.TypeEnum.PAYOUT);
    }

    private PaymentRequest paymentRequest(UUID internalTransactionId, Integer methodId, BigDecimal amount) {
        return new PaymentRequest()
                .internalTransactionUid(internalTransactionId)
                .methodId(methodId)
                .amount(amount);
    }

    private Mono<String> updateTransaction(UUID internalTransactionId, PaymentResponse response, UUID userId) {
        if (PaymentStatus.SUCCESS.name().equals(response.getStatus())) {
            return transactionService.success(internalTransactionId, response.getProviderTransactionId(), userId)
                    .thenReturn(TransactionStatus.SUCCESS.name());
        } else {
            log.error("Payment Service не удалось произвести пополнение, статус {}", response.getStatus());
            return transactionService.failed(internalTransactionId, response.getProviderTransactionId(), userId)
                    .then(Mono.error(new ExternalServiceUnavailableException(Services.PAYMENT_SERVICE)));
        }
    }
}
