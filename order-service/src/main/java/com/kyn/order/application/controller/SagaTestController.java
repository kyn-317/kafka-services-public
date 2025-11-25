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
import com.kyn.common.messages.CartRequest;
import com.kyn.common.messages.inventory.CartInventoryResponse;
import com.kyn.common.messages.payment.CartPaymentResponse;
import com.kyn.order.common.dto.CartOrderWorkflowActionDto;
import com.kyn.order.common.enums.WorkflowAction;
import com.kyn.order.common.service.CartOrderFulfillmentService;
import com.kyn.order.common.service.CartWorkflowActionRetriever;
import com.kyn.order.common.service.CartWorkflowActionTracker;
import com.kyn.order.message.orchestrator.interfaces.CartInventoryStep;
import com.kyn.order.message.orchestrator.interfaces.CartPaymentStep;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("saga-test")
@RequiredArgsConstructor
@Slf4j
public class SagaTestController {

    private final CartPaymentStep paymentStep;
    private final CartInventoryStep inventoryStep;
    private final CartOrderFulfillmentService fulfillmentService;
    private final CartWorkflowActionTracker actionTracker;
    private final CartWorkflowActionRetriever actionRetriever;

    // Order workflow 상태 조회
    @GetMapping("/workflow/{orderId}")
    public Flux<CartOrderWorkflowActionDto> getWorkflowActions(@PathVariable UUID orderId) {
        return actionRetriever.retrieve(orderId);
    }

    // Payment Step 테스트 - Payment Request 시작
    @PostMapping("/payment/start/{orderId}")
    public Mono<ResponseEntity<String>> startPayment(@PathVariable UUID orderId) {
        return fulfillmentService.get(orderId)
                .flatMapMany(paymentStep::send)
                .collectList()
                .map(requests -> {
                    log.info("Payment requests generated: {}", requests);
                    return ResponseEntity.ok("Payment step initiated for order: " + orderId);
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to start payment step"));
    }

    // Payment Success 응답 시뮬레이션
    @PostMapping("/payment/success")
    public Mono<ResponseEntity<String>> simulatePaymentSuccess(@RequestBody CartPaymentResponse.Processed response) {
        return Flux.from(paymentStep.onSuccess(response))
                .collectList()
                .map(requests -> {
                    log.info("Payment success processed. Next step requests: {}", requests);
                    return ResponseEntity.ok("Payment success processed for order: " + response.responseItem().getOrderId());
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to process payment success"));
    }

    // Payment Failure 응답 시뮬레이션
    @PostMapping("/payment/failure")
    public Mono<ResponseEntity<String>> simulatePaymentFailure(@RequestBody CartPaymentResponse.Declined response) {
        return Flux.from(paymentStep.onFailure(response))
                .collectList()
                .map(requests -> {
                    log.info("Payment failure processed. Compensation requests: {}", requests);
                    return ResponseEntity.ok("Payment failure processed for order: " + response.responseItem().getOrderId());
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to process payment failure"));
    }

    // Inventory Step 테스트 - Inventory Request 시작
    @PostMapping("/inventory/start/{orderId}")
    public Mono<ResponseEntity<String>> startInventory(@PathVariable UUID orderId) {
        return fulfillmentService.get(orderId)
                .flatMapMany(inventoryStep::send)
                .collectList()
                .map(requests -> {
                    log.info("Inventory requests generated: {}", requests);
                    return ResponseEntity.ok("Inventory step initiated for order: " + orderId);
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to start inventory step"));
    }

    // Inventory Success 응답 시뮬레이션
    @PostMapping("/inventory/success")
    public Mono<ResponseEntity<String>> simulateInventorySuccess(@RequestBody CartInventoryResponse.Deducted response) {
        return Flux.from(inventoryStep.onSuccess(response))
                .collectList()
                .map(requests -> {
                    log.info("Inventory success processed. Next step requests: {}", requests);
                    return ResponseEntity.ok("Inventory success processed for order: " + response.responseItem().getOrderId());
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to process inventory success"));
    }

    // Inventory Failure 응답 시뮬레이션
    @PostMapping("/inventory/failure")
    public Mono<ResponseEntity<String>> simulateInventoryFailure(@RequestBody CartInventoryResponse.Declined response) {
        return Flux.from(inventoryStep.onFailure(response))
                .collectList()
                .map(requests -> {
                    log.info("Inventory failure processed. Compensation requests: {}", requests);
                    return ResponseEntity.ok("Inventory failure processed for order: " + response.responseItem().getOrderId());
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to process inventory failure"));
    }

    // 수동으로 Workflow Action 추가 (테스트용)
    @PostMapping("/workflow/track/{orderId}")
    public Mono<ResponseEntity<String>> trackWorkflowAction(
            @PathVariable UUID orderId,
            @RequestBody WorkflowActionRequest request) {
        return actionTracker.track(orderId, request.getAction())
                .map(v -> ResponseEntity.ok("Workflow action tracked: " + request.getAction() + " for order: " + orderId))
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to track workflow action"));
    }

    // Order 완료 처리
    @PostMapping("/order/complete/{orderId}")
    public Mono<ResponseEntity<OrderSummaryDto>> completeOrder(@PathVariable UUID orderId) {
        return fulfillmentService.complete(orderId)
                .map(ResponseEntity::ok)
                .onErrorReturn(ResponseEntity.badRequest().build());
    }

    // Order 취소 처리
    @PostMapping("/order/cancel/{orderId}")
    public Mono<ResponseEntity<OrderSummaryDto>> cancelOrder(@PathVariable UUID orderId) {
        return fulfillmentService.cancel(orderId)
                .map(ResponseEntity::ok)
                .onErrorReturn(ResponseEntity.badRequest().build());
    }

    // Payment 보상 트랜잭션 시뮬레이션
    @PostMapping("/payment/compensate")
    public Mono<ResponseEntity<String>> compensatePayment(@RequestBody OrderSummaryDto orderSummary) {
        return Flux.from(paymentStep.compensate(orderSummary))
                .collectList()
                .map(requests -> {
                    log.info("Payment compensation requests: {}", requests);
                    return ResponseEntity.ok("Payment compensation initiated for order: " + orderSummary.getOrderId());
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to compensate payment"));
    }

    // Inventory 보상 트랜잭션 시뮬레이션
    @PostMapping("/inventory/compensate")
    public Mono<ResponseEntity<String>> compensateInventory(@RequestBody OrderSummaryDto orderSummary) {
        return Flux.from(inventoryStep.compensate(orderSummary))
                .collectList()
                .map(requests -> {
                    log.info("Inventory compensation requests: {}", requests);
                    return ResponseEntity.ok("Inventory compensation initiated for order: " + orderSummary.getOrderId());
                })
                .onErrorReturn(ResponseEntity.badRequest().body("Failed to compensate inventory"));
    }

    // 전체 Saga 워크플로우 상태 조회
    @GetMapping("/order/status/{orderId}")
    public Mono<ResponseEntity<OrderSummaryDto>> getOrderStatus(@PathVariable UUID orderId) {
        return fulfillmentService.get(orderId)
                .map(ResponseEntity::ok)
                .onErrorReturn(ResponseEntity.notFound().build());
    }

    // Workflow Action Request DTO
    public static class WorkflowActionRequest {
        private WorkflowAction action;

        public WorkflowAction getAction() {
            return action;
        }

        public void setAction(WorkflowAction action) {
            this.action = action;
        }
    }
} 