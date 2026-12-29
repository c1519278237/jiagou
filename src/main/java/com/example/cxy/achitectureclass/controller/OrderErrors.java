package com.example.cxy.achitectureclass.controller;

import com.example.cxy.achitectureclass.service.OrderProblem;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.Map;

@RestControllerAdvice(assignableTypes = {OrderController.class, LineItemController.class})
public class OrderErrors {
    @ExceptionHandler(OrderProblem.class)
    ResponseEntity<Map<String,String>> business(OrderProblem ex) {
        return ResponseEntity.status(ex.status).body(Map.of("code", ex.status.name(), "message", ex.getMessage()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<Map<String,String>> invalid() {
        return ResponseEntity.badRequest().body(Map.of("code", "BAD_REQUEST", "message", "请检查请求体及参数类型"));
    }
}
