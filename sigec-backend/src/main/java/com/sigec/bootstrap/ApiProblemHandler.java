package com.sigec.bootstrap;

import com.sigec.shared.InvalidDecimalException;
import com.sigec.shared.InvalidPageException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiProblemHandler {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    @ExceptionHandler(InvalidDecimalException.class)
    public ResponseEntity<ProblemDetail> invalidDecimal(HttpServletRequest request) {
        return problem(request, "INVALID_DECIMAL", "Décimal invalide", "Valeur décimale hors contrat.");
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            InvalidPageException.class})
    public ResponseEntity<ProblemDetail> invalidRequest(HttpServletRequest request) {
        return problem(request, "INVALID_REQUEST", "Requête invalide", "La requête ne respecte pas le contrat.");
    }

    private ResponseEntity<ProblemDetail> problem(HttpServletRequest request, String code,
            String title, String detail) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        body.setTitle(title);
        body.setInstance(URI.create(request.getRequestURI()));
        body.setProperty("code", code);
        body.setProperty("correlationId", request.getAttribute(CorrelationIdFilter.ATTRIBUTE));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).contentType(PROBLEM_JSON).body(body);
    }
}
