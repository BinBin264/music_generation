package com.pbl6.music.service;

import com.pbl6.music.dto.response.PaymentInfoResponseDTO;

import java.math.BigDecimal;
import java.util.UUID;

public interface IPaymentService {

    PaymentInfoResponseDTO getPaymentInfo(UUID userId, Long musicId);

    /** Unlocks the song named in the transfer content when the amount covers its price. */
    void confirmTransfer(String content, BigDecimal amount);
}
