package com.pbl6.music.service.impl;

import com.pbl6.music.dto.response.MusicResponseDTO;
import com.pbl6.music.dto.response.PaymentInfoResponseDTO;
import com.pbl6.music.entity.MusicEntity;
import com.pbl6.music.repository.MusicRepository;
import com.pbl6.music.service.IMusicService;
import com.pbl6.music.service.IPaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class PaymentServiceImpl implements IPaymentService {

    /** Letters and digits only, because banks drop other characters from the transfer content. */
    private static final String CONTENT_PREFIX = "MUSIC";
    private static final Pattern CONTENT = Pattern.compile(CONTENT_PREFIX + "(\\d{1,18})", Pattern.CASE_INSENSITIVE);

    private final IMusicService musicService;
    private final MusicRepository musicRepository;
    private final String bankId;
    private final String bankAccount;

    public PaymentServiceImpl(IMusicService musicService, MusicRepository musicRepository,
                              @Value("${app.payment.bank-id}") String bankId,
                              @Value("${app.payment.bank-account}") String bankAccount) {
        this.musicService = musicService;
        this.musicRepository = musicRepository;
        this.bankId = bankId;
        this.bankAccount = bankAccount;
    }

    @Override
    public PaymentInfoResponseDTO getPaymentInfo(UUID userId, Long musicId) {
        MusicResponseDTO music = musicService.getOwn(userId, musicId);
        String content = CONTENT_PREFIX + musicId;
        return new PaymentInfoResponseDTO(music.getPriceResponse(), content,
                qrUrl(music.getPriceResponse(), content), music.isPurchasedResponse());
    }

    @Override
    @Transactional
    public void confirmTransfer(String content, BigDecimal amount) {
        Matcher matcher = CONTENT.matcher(content);
        if (!matcher.find()) {
            log.info("Ignored a transfer that names no song");
            return;
        }
        Long musicId = Long.valueOf(matcher.group(1));
        Optional<MusicEntity> music = musicRepository.findById(musicId);
        if (music.isEmpty()) {
            log.warn("Received a transfer for unknown song {}", musicId);
        } else if (amount.compareTo(music.get().getPrice()) < 0) {
            log.warn("Received only {} for song {}", amount, musicId);
        } else {
            music.get().setPurchased(true);
        }
    }

    private String qrUrl(BigDecimal amount, String content) {
        if (bankAccount.isBlank()) {
            return null;
        }
        return UriComponentsBuilder.fromHttpUrl("https://img.vietqr.io/image/{bank}-{account}-qr_only.png")
                .queryParam("amount", amount.toBigInteger())
                .queryParam("addInfo", content)
                .buildAndExpand(bankId, bankAccount)
                .toUriString();
    }
}
