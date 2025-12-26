package com.parolaraul.recipeapi.rest.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;

public final class HttpExceptionFactory {

    // 500 Internal Server Error - CRÍTICO (Marca o Span como ERRO)
    public static ResponseEntity<HttpErrorResponse> serverError(String error, String message, Exception ex) {
        Span span = Span.current();

        span.recordException(ex);
        // Define o status do Span como ERRO
        span.setStatus(StatusCode.ERROR, message);

        // Atributos para ajudar na busca
        span.setAttribute("http.response.status_code", 500);
        span.setAttribute("error.type", error);
        span.setAttribute("error.message", message);

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new HttpErrorResponse(error, message));
    }

    public static ResponseEntity<HttpErrorResponse> notFound(String error, String message) {
        Span span = Span.current();

        // Apenas registramos que aconteceu, sem marcar o span como erro
        span.setAttribute("http.response.status_code", 404);
        span.setAttribute("error.type", "Not Found");

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new HttpErrorResponse(error, message));
    }

    public static ResponseEntity<HttpErrorResponse> badRequest(String error, String message) {
        Span span = Span.current();

        span.setAttribute("http.response.status_code", 400);
        span.setAttribute("error.type", "Validation Error");
        span.setAttribute("error.details", message);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new HttpErrorResponse(error, message));
    }

    public static ResponseEntity<HttpErrorResponse> unauthorized(String error, String message) {
        Span span = Span.current();

        span.setAttribute("http.response.status_code", 401);
        span.setAttribute("security.auth_error", true);

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new HttpErrorResponse(error, message));
    }
}