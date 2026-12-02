package com.example.individualsapi.controller;

import com.example.individuals.api.TransactionServiceApi;
import com.example.individuals.dto.*;
import com.example.individualsapi.saga.DepositSaga;
import com.example.individualsapi.saga.WithdrawalSaga;
import com.example.individualsapi.service.TransactionService;
import com.example.individualsapi.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;


@RestController
@RequiredArgsConstructor
public class TransactionController implements TransactionServiceApi {

    private final TransactionService transactionService;
    private final DepositSaga depositSaga;
    private final WithdrawalSaga withdrawalSaga;

    @Override
    public Mono<ResponseEntity<Flux<TransactionStatusResponse>>> getTransactionsByFilter(TransactionFilterRequest transactionFilterRequest, ServerWebExchange exchange) {
        return Mono.just(ResponseEntity.ok(transactionService.findBy(transactionFilterRequest)));
    }

    @Override
    public Mono<ResponseEntity<TransactionStatusResponse>> getTransactionsStatusById(UUID transactionId, ServerWebExchange exchange) {
        return JwtUtil.extractIndividualId(exchange)
                .flatMap(id -> transactionService.findByIdAndUserId(transactionId, id))
                .map(ResponseEntity::ok);
    }

    @Override
    public Mono<ResponseEntity<TransactionConfirmResponse>> transactionConfirm(Mono<TransactionConfirmRequest> body, ServerWebExchange exchange) {
        return Mono.zip(JwtUtil.extractIndividualId(exchange), body)
                .flatMap(tuple -> {
                    TransactionConfirmRequest request = tuple.getT2();
                    UUID individualId = tuple.getT1();
                    String type = request.getType();
                    if ("DEPOSIT".equals(type)) {
                        return depositSaga.process((DepositConfirmRequest) request, individualId);
                    } else if ("WITHDRAWAL".equals(type)) {
                        return withdrawalSaga.process((WithdrawalConfirmRequest) request, individualId);
                    } else {
                        return transactionService.transactionConfirm(request, tuple.getT1());
                    }
                })
                .map(response -> new ResponseEntity<>(response, HttpStatus.CREATED));
        /*
        return
                .map(individualId -> {

                    if ("DEPOSIT".equals(request.getType())) {
                        return depositSaga.process((DepositConfirmRequest) request);
                    } else if ("WITHDRAWAL".equals(request.getType())) {
                        return withdrawalSaga.process((WithdrawalConfirmRequest) request);
                    } else {
                        return transactionService.transactionConfirm(request);
                    }
                })
                .map(response -> new ResponseEntity<>(response, HttpStatus.CREATED));*/
    }

    @Override
    public Mono<ResponseEntity<TransactionInitResponse>> transactionInit
            (Mono<TransactionInitRequest> transactionInitRequest, ServerWebExchange exchange) {
        return Mono.zip(transactionInitRequest, JwtUtil.extractIndividualId(exchange))
                .flatMap(tuple -> transactionService.transactionInit(tuple.getT1(), tuple.getT2()))
                .map(response -> new ResponseEntity<>(response, HttpStatus.CREATED));
    }
}
