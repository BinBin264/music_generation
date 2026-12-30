package com.pbl6.music.exception;

import com.pbl6.music.util.ResponseData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.Date;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ResponseData<Object>> handleApiException(ApiException exception, WebRequest request) {
        if (exception.getErrorCode().getStatusCode().is5xxServerError()) {
            log.error("Request failed", exception);
        }
        return response(exception.getErrorCode(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ResponseData<Object>> handleInvalidBody(MethodArgumentNotValidException exception, WebRequest request) {
        ResponseEntity<ResponseData<Object>> response = response(ErrorCode.INVALID_DATA, request);
        exception.getBindingResult().getFieldErrors().forEach(error ->
                response.getBody().additionalProperty(error.getField(), error.getDefaultMessage()));
        return response;
    }

    @ExceptionHandler({
            HandlerMethodValidationException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MultipartException.class,
            ServletRequestBindingException.class
    })
    ResponseEntity<ResponseData<Object>> handleInvalidRequest(WebRequest request) {
        return response(ErrorCode.INVALID_DATA, request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ResponseData<Object>> handleTooLargeUpload(WebRequest request) {
        return response(ErrorCode.FILE_TOO_LARGE, request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ResponseData<Object>> handleFailedLogin(WebRequest request) {
        return response(ErrorCode.UNAUTHENTICATED, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ResponseData<Object>> handleAccessDenied(WebRequest request) {
        return response(ErrorCode.UNAUTHORIZED, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ResponseData<Object>> handleDataConflict(DataIntegrityViolationException exception, WebRequest request) {
        log.warn("Request conflicts with stored data", exception);
        return response(ErrorCode.DATA_CONFLICT, request);
    }

    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<ResponseData<Object>> handleUnexpected(RuntimeException exception, WebRequest request) {
        log.error("Unexpected error", exception);
        return response(ErrorCode.UNCATEGORIZED_EXCEPTION, request);
    }

    private static ResponseEntity<ResponseData<Object>> response(ErrorCode errorCode, WebRequest request) {
        ResponseData<Object> body = new ResponseData<>();
        body.setTimestamp(new Date());
        body.setStatus(errorCode.getStatusCode().value());
        body.setCode(errorCode.getCode());
        body.setMessage(errorCode.getMessage());
        body.setError(errorCode.name());
        body.setPath(request.getDescription(false).replace("uri=", ""));
        return ResponseEntity.status(errorCode.getStatusCode()).body(body);
    }
}
