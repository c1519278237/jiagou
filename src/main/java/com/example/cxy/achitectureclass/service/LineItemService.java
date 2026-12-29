package com.example.cxy.achitectureclass.service;

import com.example.cxy.achitectureclass.dao.LineItemDao;
import com.example.cxy.achitectureclass.dao.OrderDao;
import com.example.cxy.achitectureclass.dto.LineItemInfo;
import com.example.cxy.achitectureclass.entity.Order;
import com.example.cxy.achitectureclass.entity.OrderDetail;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.example.cxy.achitectureclass.service.OrderProblem.*;

@Service
@RequiredArgsConstructor
public class LineItemService {
    private final LineItemDao lines;
    private final OrderDao orders;

    @Transactional(readOnly = true)
    public List<LineItemInfo> getLineItemsInfoForOrder(Long orderId) {
        Order order = active(orders.findById(positive(orderId)), "订单");
        return group(List.of(order)).get(orderId);
    }

    Map<Long, List<LineItemInfo>> group(List<Order> rows) {
        Map<Long, List<LineItemInfo>> grouped = new HashMap<>();
        if (rows.isEmpty()) return grouped;
        for (Order order : rows) {
            List<LineItemInfo> details = new ArrayList<>();
            order.getOrderDetails().stream()
                    .filter(d -> Integer.valueOf(0).equals(d.getIsDeleted()))
                    .sorted(Comparator.comparing(OrderDetail::getId))
                    .map(LineItemInfo::from).forEach(details::add);
            grouped.put(order.getId(), details);
        }
        lines.findByOrderIdInAndIsDeletedOrderByIdAsc(grouped.keySet(), 0)
                .forEach(row -> grouped.get(row.getOrder().getId()).add(LineItemInfo.from(row)));
        return grouped;
    }
}
