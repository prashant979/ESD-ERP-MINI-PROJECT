package com.esd.erp.exception;

/** Business rule violation, e.g. intake full or student not eligible. Returns 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
