package com.novacore.shared.error;

import java.util.Map;
import java.util.Objects;

import com.novacore.shared.web.RequestIdFilter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Format d'erreur unique pour toute l'API (RFC 9457 - Problem Details),
 * enrichi d'un {@code code} stable exploitable par le frontend.
 */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final MeterRegistry meters;

	GlobalExceptionHandler(MeterRegistry meters) {
		this.meters = meters;
	}

	/**
	 * Erreur inattendue (catalogue §22, suivi des erreurs) : trace complète dans le journal avec l'identifiant de
	 * requête, compteur {@code novacore.errors.unexpected} pour l'alerte, et réponse 500 sans détail interne.
	 * Les refus de Spring Security sont laissés à leurs propres gestionnaires (401/403).
	 */
	@ExceptionHandler(Exception.class)
	ProblemDetail handleUnexpected(Exception ex) throws Exception {
		if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
			throw ex;
		}
		String requestId = RequestIdFilter.current();
		log.error("Erreur inattendue [requestId={}]", requestId, ex);
		meters.counter("novacore.errors.unexpected", "exception", ex.getClass().getSimpleName()).increment();
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
				"Une erreur inattendue s'est produite. Si elle persiste, transmettez l'identifiant de requête au support.");
		problem.setProperty("code", "INTERNAL_ERROR");
		problem.setProperty("requestId", requestId);
		return problem;
	}

	@ExceptionHandler(ApiException.class)
	ProblemDetail handleApiException(ApiException ex) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.status(), ex.getMessage());
		problem.setProperty("code", ex.code());
		return problem;
	}

	/** Filet de sécurité pour les courses sur les contraintes d'unicité. */
	@ExceptionHandler(DataIntegrityViolationException.class)
	ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
		log.warn("Violation de contrainte d'intégrité : {}", ex.getMostSpecificCause().getMessage());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"Cette opération entre en conflit avec des données existantes.");
		problem.setProperty("code", "CONFLICT");
		return problem;
	}

	/** Deux modifications simultanées de la même ressource (verrou optimiste {@code @Version}). */
	@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
	ProblemDetail handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
		log.debug("Conflit de mise à jour concurrente : {}", ex.getMessage());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
				"La ressource a été modifiée entre-temps. Rechargez-la puis réessayez.");
		problem.setProperty("code", "CONCURRENT_UPDATE");
		return problem;
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = ex.getBody();
		problem.setDetail("La requête contient des champs invalides.");
		problem.setProperty("code", "VALIDATION_FAILED");
		problem.setProperty("errors", ex.getBindingResult()
			.getFieldErrors()
			.stream()
			.map(error -> Map.of("field", error.getField(), "message",
					Objects.requireNonNullElse(error.getDefaultMessage(), "Valeur invalide")))
			.toList());
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	/** Fichier au-delà de la limite multipart (spring.servlet.multipart.max-file-size). */
	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Le fichier est trop volumineux (2 Mo maximum).");
		problem.setProperty("code", "FILE_TOO_LARGE");
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

}
