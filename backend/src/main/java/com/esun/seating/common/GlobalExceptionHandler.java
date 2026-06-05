package com.esun.seating.common;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * 共用層 - 全域例外處理。
 *
 * <p>將各類例外轉為一致的 {@link ApiResponse} 格式，並避免把資料庫底層
 * 錯誤訊息直接外洩給前端（資安考量）。HTTP 狀態碼對應：
 * <ul>
 *   <li>400 Bad Request：輸入驗證 / 格式 / 業務規則錯誤（前端可修正）。</li>
 *   <li>409 Conflict：資料完整性衝突（外鍵 / 唯一鍵）。</li>
 *   <li>500 Internal Server Error：其他未預期錯誤。</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 輸入驗證失敗（例如員編非 5 碼、座位序號非正整數）。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .distinct()
                .collect(Collectors.joining("；"));
        return ResponseEntity.badRequest().body(ApiResponse.error("輸入資料有誤：" + msg));
    }

    /** 路徑 / 查詢參數的型別約束違反。 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraint(ConstraintViolationException ex) {
        String msg = ex.getConstraintViolations().stream()
                .map(v -> v.getMessage())
                .distinct()
                .collect(Collectors.joining("；"));
        return ResponseEntity.badRequest().body(ApiResponse.error("輸入資料有誤：" + msg));
    }

    /** 請求本文無法解析（例如 JSON 格式錯誤、欄位型別不符）。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error("請求格式錯誤，無法解析。"));
    }

    /** 參數型別不符（例如預期數字卻給文字）。 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error("參數型別錯誤：" + ex.getName()));
    }

    /** 業務邏輯例外（例如重複指派同一座位 / 同一員工）。 */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.getMessage()));
    }

    /** 資料完整性違反（例如外鍵 / 唯一鍵衝突）。 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleIntegrity(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error("座位資料衝突，請重新整理後再試。"));
    }

    /** 其他未預期錯誤。對外不洩漏細節，但在伺服器端記錄完整堆疊以利排查。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleOther(Exception ex) {
        log.error("Unexpected error handling request", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("系統發生未預期錯誤，請稍後再試。"));
    }
}
