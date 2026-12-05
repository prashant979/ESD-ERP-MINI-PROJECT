package com.esd.erp.exception;

/** An outside service (Google) could not be reached. Returns 503. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
