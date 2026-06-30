package com.kirana.kiranaregister.Transaction.controller;

import com.kirana.kiranaregister.Transaction.dto.TransactionRequestDto;
import com.kirana.kiranaregister.Transaction.dto.TransactionResponseDto;
import com.kirana.kiranaregister.Transaction.service.TransactionService;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;


/**
 * TransactionController
 * ---------------------
 *
 * This is the REST API layer for transactions.
 *
 * Responsibilities:
 * - Accept HTTP requests
 * - Extract authenticated user information
 * - Delegate business logic to TransactionService
 *
 * Important:
 * No business logic here
 * Only request handling and authorization
 */
@EnableWebSecurity
@EnableMethodSecurity
@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /**
     * Creates a new transaction (CREDIT or DEBIT).
     *
     * Security:
     * - Accessible to both USER and ADMIN roles
     *
     * Flow:
     * - Extract userId from JWT (Authentication object)
     * - Pass request to service layer
     *
     * @param request transaction request payload
     * @param authentication injected by Spring Security
     * @return created transaction response
     */
    @PostMapping(
            consumes = "application/json",
            produces = "application/json"
    )
    @PreAuthorize("hasRole('ADMIN') or hasRole('USER')")
    public ResponseEntity<TransactionResponseDto> createTransaction(
            @RequestBody TransactionRequestDto request,
            Authentication authentication
    ) {

        // authentication.getName() holds userId from JWT subject
        Integer userId = Integer.valueOf(authentication.getName());

        return ResponseEntity.ok(
                transactionService.createTransaction(userId, request)
        );
    }

}
