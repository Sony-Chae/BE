package com.sonchae.global.payload.exception;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.global.payload.code.error.CommonErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice(annotations = {RestController.class})
public class ExceptionAdvice extends ResponseEntityExceptionHandler {

    @ExceptionHandler(GeneralException.class)
    public ResponseEntity<ReasonDTO> onGeneralException(GeneralException e, HttpServletRequest request) {
        ReasonDTO reason = e.getErrorReasonHttpStatus();
        log.warn("[{}] {} - {}", request.getMethod(), request.getRequestURI(), reason.code());
        return ResponseEntity.status(reason.httpStatus()).body(reason);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ReasonDTO> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(ConstraintViolation::getMessage)
                .orElse(CommonErrorCode._BAD_REQUEST.getMessage());
        return ResponseEntity.badRequest().body(badRequest(message));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> fe.getCode() != null && fe.getCode().contains("typeMismatch")
                        ? fe.getField() + " 필드의 형식이 올바르지 않습니다."
                        : fe.getDefaultMessage())
                .orElse(CommonErrorCode._BAD_REQUEST.getMessage());
        return super.handleExceptionInternal(e, badRequest(message), headers, status, request);
    }

    /** /api/products/abc 처럼 경로변수·파라미터 타입이 맞지 않는 경우 */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String name = e.getPropertyName() != null ? e.getPropertyName() : "요청 값";
        return super.handleExceptionInternal(e, badRequest(name + " 의 형식이 올바르지 않습니다."), headers, status, request);
    }

    /** @RequestParam 등에 직접 붙인 제약조건 위반 (Spring 6.1+ 내장 메서드 검증) */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = e.getAllErrors().stream()
                .findFirst()
                .map(err -> err.getDefaultMessage())
                .orElse(CommonErrorCode._BAD_REQUEST.getMessage());
        return super.handleExceptionInternal(e, badRequest(message), headers, status, request);
    }

    /** MyBatis에서도 중복 키 등 제약조건 위반은 스프링 예외로 변환되어 여기로 들어온다. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ReasonDTO> onDataIntegrityViolation(DataIntegrityViolationException e) {
        log.warn("Data Integrity Violation: {}", e.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(CommonErrorCode._CONFLICT.getReasonHttpStatus());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ReasonDTO> handleException(Exception e) {
        log.error("Unhandled exception", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(CommonErrorCode._INTERNAL_SERVER_ERROR.getReasonHttpStatus());
    }

    private ReasonDTO badRequest(String message) {
        return new ReasonDTO(HttpStatus.BAD_REQUEST, CommonErrorCode._BAD_REQUEST.getCode(), message);
    }
}
