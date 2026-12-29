package com.example.cxy.achitectureclass.dto;

import com.example.cxy.achitectureclass.entity.Item;
import com.example.cxy.achitectureclass.entity.LineItem;
import com.example.cxy.achitectureclass.entity.OrderDetail;
import lombok.Value;
import java.util.Date;

@Value
public class LineItemInfo {
    String source;
    Long id;
    Long orderId;
    Long itemId;
    String itemName;
    String price;
    Long quantity;
    Date createTime;
    Date updateTime;
    Date deletedTime;
    Integer isDeleted;

    public Long getNum() { return quantity; }

    public static LineItemInfo from(OrderDetail row) {
        Item item = row.getItem();
        return new LineItemInfo("order_detail", row.getId(), row.getOrder().getId(),
                item == null ? null : item.getId(), item == null ? null : item.getItemName(),
                item == null ? null : item.getPrice(), row.getNum() == null ? null : row.getNum().longValue(),
                row.getCreateTime(), row.getUpdateTime(), row.getDeletedTime(), row.getIsDeleted());
    }

    // Old line_item rows have no product foreign key. Do not invent a product.
    public static LineItemInfo from(LineItem row) {
        return new LineItemInfo("line_item", row.getId(), row.getOrder().getId(), null, null, null,
                row.getQuantity(), row.getCreateTime(), row.getUpdateTime(), row.getDeletedTime(), row.getIsDeleted());
    }
}
