package com.example.shortener.service;

import org.springframework.http.HttpStatus;

public class ServiceException extends RuntimeException {
    public final String code;
    public final HttpStatus status;
    public ServiceException(String code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }
}
