package com.example.taskmanagement.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest("POST", "/api/test");
    }

    @Test
    void handlesValidationAndConstraintViolations() throws Exception {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "target");
        binding.addError(new FieldError("target", "name", "first"));
        binding.addError(new FieldError("target", "name", "second"));
        MethodParameter param = new MethodParameter(Object.class.getMethod("toString"), -1);

        ResponseEntity<ErrorResponse> validationResp = handler.handleValidation(
                new MethodArgumentNotValidException(param, binding), request);
        assertThat(validationResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(validationResp.getBody().fieldErrors()).containsEntry("name", "first");

        ConstraintViolation<?> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn("id");
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn("must be positive");

        ResponseEntity<ErrorResponse> constraintResp = handler.handleConstraintViolation(
                new ConstraintViolationException(Set.of(violation)), request);
        assertThat(constraintResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(constraintResp.getBody().fieldErrors()).containsEntry("id", "must be positive");
    }

    @Test
    void handlesMalformedAuthenticationConflictNotFoundAndUnexpectedErrors() {
        ResponseEntity<ErrorResponse> unreadable = handler.handleMalformedRequest(
                new HttpMessageNotReadableException("bad", mock(HttpInputMessage.class)), request);
        assertThat(unreadable.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<ErrorResponse> typeMismatch = handler.handleMalformedRequest(
                new MethodArgumentTypeMismatchException("abc", Long.class, "id", null, null), request);
        assertThat(typeMismatch.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<ErrorResponse> auth = handler.handleAuthentication(
                new BadCredentialsException("bad"), request);
        assertThat(auth.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        ResponseEntity<ErrorResponse> notFound = handler.handleNotFound(
                new ResourceNotFoundException("missing"), request);
        assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<ErrorResponse> duplicate = handler.handleDuplicate(
                new DuplicateEmailException("a@example.com"), request);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<ErrorResponse> conflict = handler.handleConflict(
                new ResourceConflictException("conflict"), request);
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflict.getBody().message()).isEqualTo("conflict");

        ResponseEntity<ErrorResponse> integrity = handler.handleConflict(
                new DataIntegrityViolationException("fk"), request);
        assertThat(integrity.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(integrity.getBody().message()).isEqualTo("The request conflicts with existing data");

        ResponseEntity<ErrorResponse> method = handler.handleMethodNotSupported(
                new HttpRequestMethodNotSupportedException("PUT"), request);
        assertThat(method.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);

        ResponseEntity<ErrorResponse> unexpected = handler.handleUnexpected(
                new IllegalStateException("boom"), request);
        assertThat(unexpected.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
