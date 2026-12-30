package com.pbl6.music.controller;

import com.pbl6.music.client.SePayApiKeyVerifier;
import com.pbl6.music.dto.request.SePayTransactionDTO;
import com.pbl6.music.exception.ApiException;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.service.IPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/payment")
public class PaymentController {

    private final SePayApiKeyVerifier apiKeyVerifier;
    private final IPaymentService paymentService;

    /** SePay counts any answer other than {"success": true} as a failed delivery. */
    @PostMapping("/sepay-webhook")
    public Map<String, Boolean> receiveTransaction(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody SePayTransactionDTO transaction) {
        if (!apiKeyVerifier.isValid(authorization)) {
            throw new ApiException(ErrorCode.UNAUTHENTICATED);
        }
        if (transaction.isIncoming()) {
            paymentService.confirmTransfer(transaction.content(), transaction.transferAmount());
        }
        return Map.of("success", true);
    }
}
