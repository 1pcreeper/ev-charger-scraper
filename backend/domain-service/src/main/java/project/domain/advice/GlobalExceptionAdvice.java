package project.domain.advice;

import feign.FeignException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.exception.EntityAlreadyExistsException;
import project.domain.model.exception.PropertyInvalidException;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.model.exception.StateConflictException;

import java.util.Objects;
import java.util.stream.Collectors;

@ControllerAdvice
@Slf4j
public class GlobalExceptionAdvice {

    @ExceptionHandler(EntityAlreadyExistsException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleEntityAlreadyExists(
            EntityAlreadyExistsException exception
    ) {
        return response(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(PropertyInvalidException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handlePropertyInvalid(
            PropertyInvalidException exception
    ) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler({EntityNotFoundException.class, ResourceNotFoundException.class})
    public ResponseEntity<APIBaseResponseDTO<Object>> handleNotFound(RuntimeException exception) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception
    ) {
        return response(HttpStatus.BAD_REQUEST, bindingMessage(exception.getBindingResult()));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleMethodValidation(
            HandlerMethodValidationException exception
    ) {
        String message = exception.getAllErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining("; "));
        return response(HttpStatus.BAD_REQUEST, message.isBlank() ? "Invalid request" : message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleConstraintViolation(
            ConstraintViolationException exception
    ) {
        String message = exception.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining("; "));
        return response(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler({
            MissingRequestHeaderException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<APIBaseResponseDTO<Object>> handleInvalidRequest(Exception exception) {
        log.debug("Invalid request", exception);
        return response(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleUploadSize(
            MaxUploadSizeExceededException exception
    ) {
        log.debug("Upload size limit exceeded", exception);
        return response(HttpStatus.PAYLOAD_TOO_LARGE, "Uploaded file exceeds the size limit");
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleMultipart(MultipartException exception) {
        log.debug("Invalid multipart request", exception);
        return response(HttpStatus.BAD_REQUEST, "Invalid multipart request");
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleBadCredentials() {
        return response(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleAuthentication() {
        return response(HttpStatus.UNAUTHORIZED, "Authentication required");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleAccessDenied() {
        return response(HttpStatus.FORBIDDEN, "Access denied");
    }

    @ExceptionHandler({
            DataIntegrityViolationException.class,
            ObjectOptimisticLockingFailureException.class,
            StateConflictException.class
    })
    public ResponseEntity<APIBaseResponseDTO<Object>> handleConflict(Exception exception) {
        log.debug("Resource conflict", exception);
        String message = exception instanceof StateConflictException
                ? exception.getMessage()
                : "Resource conflict. Reload and try again.";
        return response(HttpStatus.CONFLICT, message);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleMethodNotSupported() {
        return response(HttpStatus.METHOD_NOT_ALLOWED, "HTTP method not supported");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleMediaTypeNotSupported() {
        return response(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Media type not supported");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleNoResource() {
        return response(HttpStatus.NOT_FOUND, "Endpoint not found");
    }

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleFeign(FeignException exception) {
        log.error("Downstream HTTP client failed with status {}", exception.status(), exception);
        return response(HttpStatus.BAD_GATEWAY, "Downstream service request failed");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<APIBaseResponseDTO<Object>> handleException(Exception exception) {
        log.error("Unhandled request failure", exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error");
    }

    private String bindingMessage(BindingResult bindingResult) {
        String message = bindingResult.getFieldErrors().stream()
                .map(this::fieldMessage)
                .distinct()
                .collect(Collectors.joining("; "));
        return message.isBlank() ? "Invalid request" : message;
    }

    private String fieldMessage(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }

    private ResponseEntity<APIBaseResponseDTO<Object>> response(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(APIBaseResponseDTO.error(message));
    }
}
