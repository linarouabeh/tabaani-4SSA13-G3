package com.exemple.reclamation.controller;

import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import java.time.Instant;
import java.util.Objects;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class RemoteServiceExceptionHandler {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RemoteServiceExceptionHandler.class);

    @ExceptionHandler(FeignException.NotFound.class)
    public ResponseEntity<ProblemDetail> handleNotFound(FeignException.NotFound exception) {
        LOGGER.info("Remote service returned HTTP 404");
        return response(HttpStatus.NOT_FOUND, "La ressource distante est introuvable");
    }

    @ExceptionHandler(DecodeException.class)
    public ResponseEntity<ProblemDetail> handleDecode(DecodeException exception) {
        LOGGER.warn("Could not decode response from remote service");
        return response(HttpStatus.BAD_GATEWAY, "Réponse illisible d'un service distant");
    }

    @ExceptionHandler(RetryableException.class)
    public ResponseEntity<ProblemDetail> handleUnavailable(RetryableException exception) {
        LOGGER.warn("Remote service request failed due to timeout or connectivity issue");
        return response(HttpStatus.SERVICE_UNAVAILABLE, "Un service distant est indisponible");
    }

    @ExceptionHandler(FeignException.GatewayTimeout.class)
    public ResponseEntity<ProblemDetail> handleGatewayTimeout(
            FeignException.GatewayTimeout exception) {
        LOGGER.warn("Remote service returned HTTP 504");
        return response(HttpStatus.GATEWAY_TIMEOUT, "Un service distant a dépassé le délai");
    }

    @ExceptionHandler(FeignException.ServiceUnavailable.class)
    public ResponseEntity<ProblemDetail> handleServiceUnavailable(
            FeignException.ServiceUnavailable exception) {
        LOGGER.warn("Remote service returned HTTP 503");
        return response(HttpStatus.SERVICE_UNAVAILABLE, "Un service distant est indisponible");
    }

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ProblemDetail> handleUpstreamFailure(FeignException exception) {
        LOGGER.warn("Remote service returned HTTP {}", exception.status());
        return response(HttpStatus.BAD_GATEWAY, "Un service distant a renvoyé une erreur");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException exception) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining("; "));
        return response(HttpStatus.BAD_REQUEST, detail.isBlank() ? "Données invalides" : detail);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleInvalidBusinessRule(
            IllegalArgumentException exception) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(
            ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        String detail = exception.getReason() == null
                ? status.getReasonPhrase()
                : exception.getReason();
        return response(status, detail);
    }

    private ResponseEntity<ProblemDetail> response(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("timestamp", Instant.now());
        return ResponseEntity.status(status).body(problem);
    }
}
