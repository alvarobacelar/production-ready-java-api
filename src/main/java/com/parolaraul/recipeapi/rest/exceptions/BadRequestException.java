package com.parolaraul.recipeapi.rest.exceptions;

import io.opentelemetry.api.trace.Span;

public class BadRequestException extends RuntimeException {
    public BadRequestException(String message, String entity, String param) {
        super(String.format("%s %s %s", message, entity, param));
        Span span = Span.current();
        span.setAttribute("http.response.status_code", 400);
        span.setAttribute("error.type", "Bad Request");
        span.setAttribute("error.details", message);
    }
}
