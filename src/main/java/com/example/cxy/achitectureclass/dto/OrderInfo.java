package com.example.cxy.achitectureclass.dto;

import com.example.cxy.achitectureclass.entity.Order;
import lombok.Value;
import java.util.Date;
import java.util.List;

@Value
public class OrderInfo {
    Long id;
    Long shopId;
    Long customerId;
    int state;
    Date createTime;
    Date updateTime;
    Date deletedTime;
    Integer isDeleted;
    List<LineItemInfo> orderDetails;

    public OrderInfo(Order order, List<LineItemInfo> details) {
        id = order.getId();
        shopId = order.getShop().getId();
        customerId = order.getCustomer() == null ? null : order.getCustomer().getId();
        state = order.getState();
        createTime = order.getCreateTime();
        updateTime = order.getUpdateTime();
        deletedTime = order.getDeletedTime();
        isDeleted = order.getIsDeleted();
        orderDetails = details;
    }
}
