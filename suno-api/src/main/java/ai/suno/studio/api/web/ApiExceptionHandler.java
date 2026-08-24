package ai.suno.studio.api.web;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.log4j.Logger;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import ai.suno.studio.common.time.LegacyDates;

/**
 * Turns the exceptions the service layer throws into the platform's error body.
 */
@ControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOG = Logger.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException e, HttpServletRequest request) {
        LOG.warn("bad request on " + request.getRequestURI() + ": " + e.getMessage());
        return body(HttpStatus.BAD_REQUEST, "invalid_request", e.getMessage(), request);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> conflict(IllegalStateException e, HttpServletRequest request) {
        LOG.error("conflict on " + request.getRequestURI(), e);
        return body(HttpStatus.CONFLICT, "conflict", e.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> unexpected(Exception e, HttpServletRequest request) {
        LOG.error("unhandled error on " + request.getRequestURI(), e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "internal_error", "unexpected error", request);
    }

    private ResponseEntity<Map<String, Object>> body(HttpStatus status, String code, String message,
                                                     HttpServletRequest request) {
        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("code", code);
        payload.put("message", message);
        payload.put("path", request.getRequestURI());
        payload.put("timestamp", LegacyDates.formatPartnerTimestamp(new java.util.Date()));
        return new ResponseEntity<Map<String, Object>>(payload, status);
    }
}
