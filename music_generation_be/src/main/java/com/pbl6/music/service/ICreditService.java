package com.pbl6.music.service;

import java.util.UUID;

public interface ICreditService {

    int getBalance(UUID userId);

    /** Opens the credit account of a new user. */
    void openAccount(UUID userId);

    /** Takes the price of one song. Must run in the transaction that creates the job. */
    void charge(UUID userId, UUID jobId);

    /** Gives the price back. Must run in the transaction that marks the job as failed. */
    void refund(UUID userId, UUID jobId);
}
