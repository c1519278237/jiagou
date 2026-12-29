package com.example.cxy.achitectureclass.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.Data;
import java.util.List;

@Data
public class CreateOrderDto {
    private Long customerId;
    private Long shopId;
    // Omission keeps the original two-field request valid. Explicit null is invalid.
    @JsonSetter(nulls = Nulls.FAIL)
    private List<Entry> items;

    @Data
    public static class Entry {
        private Long shopItemId;
        private Integer quantity;
    }
}
