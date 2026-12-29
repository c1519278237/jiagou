package com.example.cxy.achitectureclass.service;

import com.example.cxy.achitectureclass.common.entity.LogicEntity;
import org.springframework.http.HttpStatus;
import java.util.Optional;

public class OrderProblem extends RuntimeException {
    public final HttpStatus status;

    public OrderProblem(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    static long positive(Long id) {
        if (id == null || id <= 0) throw new OrderProblem(HttpStatus.BAD_REQUEST, "编号必须是正整数");
        return id;
    }

    static <T extends LogicEntity> T active(Optional<T> row, String type) {
        return row.filter(entity -> Integer.valueOf(0).equals(entity.getIsDeleted()))
                .orElseThrow(() -> new OrderProblem(HttpStatus.NOT_FOUND, type + "不存在或已删除"));
    }
}
