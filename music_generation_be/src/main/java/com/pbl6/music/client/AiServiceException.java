package com.pbl6.music.client;

import lombok.Getter;

/** The AI service failed or refused the request. */
@Getter
public class AiServiceException extends RuntimeException {

    /** Safe to show to the user. */
    private final String userMessage;
    private final boolean notFound;

    public AiServiceException(String userMessage, boolean notFound, Throwable cause) {
        super(userMessage, cause);
        this.userMessage = userMessage;
        this.notFound = notFound;
    }
}
