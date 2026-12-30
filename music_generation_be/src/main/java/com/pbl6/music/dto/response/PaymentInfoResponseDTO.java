package com.pbl6.music.dto.response;

import java.math.BigDecimal;

/** qrUrl is null when no bank account is configured. */
public record PaymentInfoResponseDTO(BigDecimal amount, String transferContent, String qrUrl, boolean purchased) {
}
