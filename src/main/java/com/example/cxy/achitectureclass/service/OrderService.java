package com.example.cxy.achitectureclass.service;

import com.example.cxy.achitectureclass.dao.*;
import com.example.cxy.achitectureclass.dto.CreateOrderDto;
import com.example.cxy.achitectureclass.dto.OrderInfo;
import com.example.cxy.achitectureclass.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;
import static com.example.cxy.achitectureclass.service.OrderProblem.*;
import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {
    private static final int UNPAID = 0, CONFIRMED = 1, CANCELLED = 2, PAID = 3;
    private final ShopDao shops;
    private final CustomerDao customers;
    private final ShopitemDao listings;
    private final OrderDao orders;
    private final LineItemService lines;

    public Order createOrder(CreateOrderDto request) {
        long customerId = positive(request.getCustomerId());
        long shopId = positive(request.getShopId());
        Order order = new Order();
        order.setCustomer(active(customers.findById(customerId), "顾客"));
        order.setShop(active(shops.findById(shopId), "门店"));
        order.setState(UNPAID);
        if (request.getItems() != null) {
            if (request.getItems().isEmpty()) throw new OrderProblem(BAD_REQUEST, "商品列表不能为空");
            Set<Long> seen = new HashSet<>();
            for (CreateOrderDto.Entry entry : request.getItems()) {
                if (entry == null || entry.getQuantity() == null || entry.getQuantity() < 1) {
                    throw new OrderProblem(BAD_REQUEST, "商品数量必须是正整数");
                }
                long id = positive(entry.getShopItemId());
                if (!seen.add(id)) throw new OrderProblem(BAD_REQUEST, "门店商品编号重复");
                ShopItem listing = active(listings.findById(id), "门店商品");
                if (listing.getShop() == null || !order.getShop().getId().equals(listing.getShop().getId())) {
                    throw new OrderProblem(NOT_FOUND, "本店没有该商品");
                }
                if (listing.getUpload() != 1 || listing.getItem() == null
                        || !Integer.valueOf(0).equals(listing.getItem().getIsDeleted())) {
                    throw new OrderProblem(CONFLICT, "商品未上架或不可用");
                }
                OrderDetail detail = new OrderDetail();
                detail.setOrder(order);
                detail.setItem(listing.getItem());
                detail.setNum(entry.getQuantity());
                order.getOrderDetails().add(detail);
            }
        }
        return orders.save(order);
    }

    @Transactional(readOnly = true)
    public List<OrderInfo> getOrdersForShop(Long shopId) {
        active(shops.findById(positive(shopId)), "门店");
        List<Order> rows = orders.findDistinctByShopIdAndIsDeletedOrderByIdAsc(shopId, 0);
        var grouped = lines.group(rows);
        return rows.stream().map(row -> new OrderInfo(row, grouped.get(row.getId())))
                .collect(Collectors.toList());
    }

    public boolean deleteOrder(Long id) {
        return changed(id, orders.deleteUnpaid(positive(id)));
    }

    public boolean payorder(Long id) {
        return changed(id, orders.transition(positive(id), UNPAID, PAID));
    }

    public boolean confirmOrder(Long id) {
        return changed(id, orders.transition(positive(id), PAID, CONFIRMED));
    }

    public boolean cancelOrder(Long id) {
        return changed(id, orders.transition(positive(id), PAID, CANCELLED));
    }

    private boolean changed(Long id, int count) {
        if (count == 1) return true;
        active(orders.findById(id), "订单");
        throw new OrderProblem(CONFLICT, "当前订单状态不允许此操作");
    }
}
