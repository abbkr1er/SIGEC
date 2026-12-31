package com.sigec.bootstrap;

import com.sigec.audit.AuditUnavailableException;
import com.sigec.notification.OutboxUnavailableException;
import com.sigec.shared.InvalidDecimalException;
import com.sigec.shared.InvalidPageException;
import com.sigec.shared.IdempotencyConflictException;
import com.sigec.shared.StaleVersionException;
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
        return problem(request, HttpStatus.BAD_REQUEST, "INVALID_DECIMAL", "Décimal invalide",
                "Valeur décimale hors contrat.");
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class,
            HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            InvalidPageException.class})
    public ResponseEntity<ProblemDetail> invalidRequest(HttpServletRequest request) {
        return problem(request, HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Requête invalide",
                "La requête ne respecte pas le contrat.");
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<ProblemDetail> idempotencyConflict(HttpServletRequest request) {
        return problem(request, HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT", "Clé déjà utilisée",
                "Cette clé correspond à une autre requête.");
    }

    @ExceptionHandler(StaleVersionException.class)
    public ResponseEntity<ProblemDetail> staleVersion(HttpServletRequest request) {
        return problem(request, HttpStatus.PRECONDITION_FAILED, "STALE_VERSION", "Version obsolète",
                "La ressource a été modifiée depuis sa lecture.");
    }

    @ExceptionHandler(AuditUnavailableException.class)
    public ResponseEntity<ProblemDetail> auditUnavailable(HttpServletRequest request) {
        return problem(request, HttpStatus.SERVICE_UNAVAILABLE, "AUDIT_UNAVAILABLE", "Audit indisponible",
                "La commande n'a pas été enregistrée.");
    }

    @ExceptionHandler(OutboxUnavailableException.class)
    public ResponseEntity<ProblemDetail> outboxUnavailable(HttpServletRequest request) {
        return problem(request, HttpStatus.SERVICE_UNAVAILABLE, "OUTBOX_UNAVAILABLE", "Notification indisponible",
                "La commande n'a pas été enregistrée.");
    }

    private ResponseEntity<ProblemDetail> problem(HttpServletRequest request, HttpStatus status,
            String code, String title, String detail) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setTitle(title);
        body.setInstance(URI.create(request.getRequestURI()));
        body.setProperty("code", code);
        body.setProperty("correlationId", request.getAttribute(CorrelationIdFilter.ATTRIBUTE));
        return ResponseEntity.status(status).contentType(PROBLEM_JSON).body(body);
    }
}
