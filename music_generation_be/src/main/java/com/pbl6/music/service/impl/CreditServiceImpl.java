package com.pbl6.music.service.impl;

import com.pbl6.music.entity.CreditAccountEntity;
import com.pbl6.music.entity.CreditTransactionEntity;
import com.pbl6.music.enums.CreditTransactionType;
import com.pbl6.music.exception.ApiException;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.repository.CreditAccountRepository;
import com.pbl6.music.repository.CreditTransactionRepository;
import com.pbl6.music.service.ICreditService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class CreditServiceImpl implements ICreditService {

    private final CreditAccountRepository accountRepository;
    private final CreditTransactionRepository transactionRepository;
    private final int signupCredits;
    private final int songCost;

    public CreditServiceImpl(CreditAccountRepository accountRepository,
                             CreditTransactionRepository transactionRepository,
                             @Value("${app.credit.signup}") int signupCredits,
                             @Value("${app.credit.song-cost}") int songCost) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.signupCredits = signupCredits;
        this.songCost = songCost;
    }

    @Override
    public int getBalance(UUID userId) {
        return accountRepository.findById(userId).map(CreditAccountEntity::getBalance).orElse(0);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void openAccount(UUID userId) {
        accountRepository.save(new CreditAccountEntity(userId, signupCredits));
        record(userId, null, CreditTransactionType.SIGNUP, signupCredits);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void charge(UUID userId, UUID jobId) {
        if (accountRepository.withdraw(userId, songCost) == 0) {
            throw new ApiException(ErrorCode.INSUFFICIENT_CREDIT);
        }
        record(userId, jobId, CreditTransactionType.CHARGE, -songCost);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void refund(UUID userId, UUID jobId) {
        record(userId, jobId, CreditTransactionType.REFUND, songCost);
        accountRepository.deposit(userId, songCost);
    }

    private void record(UUID userId, UUID jobId, CreditTransactionType type, int amount) {
        transactionRepository.save(CreditTransactionEntity.builder()
                .userId(userId)
                .jobId(jobId)
                .type(type)
                .amount(amount)
                .createdAt(LocalDateTime.now())
                .build());
    }
}
