package com.pbl6.music.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** The fields we need from https://developer.sepay.vn/vi/sepay-webhooks/tich-hop-webhook */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SePayTransactionDTO(@NotNull String content, @NotNull String transferType,
                                  @NotNull BigDecimal transferAmount) {

    public boolean isIncoming() {
        return "in".equals(transferType);
    }
}
