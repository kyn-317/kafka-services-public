package com.kyn.order.application.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kyn.common.dto.OrderSummaryDto;
import com.kyn.order.application.entity.PurchaseOrder;
import com.kyn.order.application.repository.PurchaseOrderRepository;
import com.kyn.order.common.dto.CartOrderDetails;
import com.kyn.order.common.dto.OrderByCart;
import com.kyn.order.common.service.CartOrderService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("order")
@RequiredArgsConstructor
public class OrderController {

    private final CartOrderService cartOrderService;


    private final PurchaseOrderRepository purchaseOrderRepository;

    @GetMapping("purchase-order")
    public Flux<PurchaseOrder> getPurchaseOrder() {
        return purchaseOrderRepository.findAll();
    }

    @PostMapping("byCart")
    public Mono<ResponseEntity<OrderSummaryDto>> placeOrderByCart(@RequestBody OrderByCart orderByCart) {
        return this.cartOrderService.placeOrderByCart(orderByCart)
                   .map(ResponseEntity.accepted()::body);
    }

    @GetMapping("/{orderId}")
    public Mono<ResponseEntity<CartOrderDetails>> getOrderDetails(@PathVariable UUID orderId){
        return this.cartOrderService.getOrderDetails(orderId)
                .map(ResponseEntity.ok()::body);
    }
}
