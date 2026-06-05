package com.esun.seating.common;

/**
 * 共用層 - 業務邏輯例外。
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
