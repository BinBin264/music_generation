package com.pbl6.music.exception;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum ErrorCode {
    UNCATEGORIZED_EXCEPTION(9999, "Uncategorized error", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_KEY(1001, "Uncategorized error", HttpStatus.BAD_REQUEST),
    USER_EXISTED(1002, "User existed", HttpStatus.BAD_REQUEST),
    USERNAME_INVALID(1003, "Username must be at least {min} characters", HttpStatus.BAD_REQUEST),
    INVALID_PASSWORD(1004, "Password must be at least {min} characters", HttpStatus.BAD_REQUEST),
    USER_NOT_EXISTED(1005, "User not existed", HttpStatus.NOT_FOUND),
    UNAUTHENTICATED(1006, "Unauthenticated", HttpStatus.UNAUTHORIZED),
    UNAUTHORIZED(1007, "You do not have permission", HttpStatus.FORBIDDEN),
    INVALID_DOB(1008, "Your age must be at least {min}", HttpStatus.BAD_REQUEST),
    USER_NOT_FOUND(1009, "User not found", HttpStatus.NOT_FOUND),
    GET_SUCCESSFUL(1010, "Get successful", HttpStatus.OK),
    ADD_SUCCESSFUL(1011, "Add successful", HttpStatus.OK),
    DELETE_SUCCESSFUL(1012, "Delete successful", HttpStatus.OK),
    UPDATE_SUCCESSFUL(1013, "Update successful", HttpStatus.OK),
    INVALID_DATA(1014, "Invalid data", HttpStatus.BAD_REQUEST),
    FULL_NAME_INVALID(1014, "Full name must be not blank", HttpStatus.BAD_REQUEST),
    MUSIC_NOT_FOUND(1015, "MUSIC not found", HttpStatus.NOT_FOUND),
    CATEGORY_NOT_FOUND(1016, "Category not found", HttpStatus.NOT_FOUND),
    EMAIL_EXISTED(1017, "Email already exists", HttpStatus.BAD_REQUEST),
    INSUFFICIENT_CREDIT(1018, "Not enough credits", HttpStatus.PAYMENT_REQUIRED),
    JOB_NOT_FOUND(1019, "Job not found", HttpStatus.NOT_FOUND),
    MUSIC_NOT_PURCHASED(1020, "This song has not been paid for", HttpStatus.PAYMENT_REQUIRED),
    MUSIC_FILE_NOT_FOUND(1021, "The file of this song is not available", HttpStatus.NOT_FOUND),
    INVALID_MIDI(1022, "The file is not a MIDI file", HttpStatus.BAD_REQUEST),
    AI_SERVICE_UNAVAILABLE(1023, "The music service is not available", HttpStatus.BAD_GATEWAY),
    DATA_CONFLICT(1024, "The request conflicts with existing data", HttpStatus.CONFLICT),
    FILE_TOO_LARGE(1025, "The file is too large", HttpStatus.PAYLOAD_TOO_LARGE),
    JOB_ACCEPTED(1026, "Job accepted", HttpStatus.ACCEPTED),
    ;

    Integer code;
    String message;
    HttpStatusCode statusCode;
}
