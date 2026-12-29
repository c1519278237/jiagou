package com.example.cxy.achitectureclass.controller;

import com.example.cxy.achitectureclass.dto.CreateOrderDto;
import com.example.cxy.achitectureclass.dto.OrderInfo;
import com.example.cxy.achitectureclass.service.OrderService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static org.springframework.web.bind.annotation.RequestMethod.*;

@Api(tags = "门店订单")
@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orders;

    @ApiOperation("创建订单")
    @PostMapping("/create")
    public ResponseEntity<String> createOrder(@RequestBody CreateOrderDto input) {
        return ResponseEntity.ok("订单创建成功，订单ID: " + orders.createOrder(input).getId());
    }

    @ApiOperation("查看门店订单及明细")
    @GetMapping("/shop/orders")
    public List<OrderInfo> getOrdersForShop(@RequestParam Long shopId) {
        return orders.getOrdersForShop(shopId);
    }

    @ApiOperation("软删除未支付订单")
    @RequestMapping(value="/deleteOrder", method={GET, POST})
    public boolean deleteOrder(@RequestParam Long orderId) {
        return orders.deleteOrder(orderId);
    }

    @ApiOperation("确认已支付的订单")
    @RequestMapping(value="/confirmOrder", method={GET, POST})
    public boolean confirmOrder(@RequestParam Long orderId) {
        return orders.confirmOrder(orderId);
    }

    @ApiOperation("取消并记录本地退款状态")
    @RequestMapping(value="/cancelOrder", method={GET, POST})
    public boolean cancelOrder(@RequestParam Long orderId) {
        return orders.cancelOrder(orderId);
    }

    @ApiOperation("仅在本地记录已支付")
    @RequestMapping(value="/payorder", method={GET, POST})
    public boolean payorder(@RequestParam Long orderId) {
        return orders.payorder(orderId);
    }
}
