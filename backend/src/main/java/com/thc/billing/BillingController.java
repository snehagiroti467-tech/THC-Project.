package com.thc.billing;

import com.thc.billing.dto.CheckoutRequest;
import com.thc.billing.dto.FeePolicyDto;
import com.thc.billing.dto.PaymentDto;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/billing")
@Tag(name = "Billing & Payments (J23-E05)", description = "Automated invoices, Card/UPI sandbox checkout, refunds, and receipts")
public class BillingController {

    private final BillingService billingService;

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/policy")
    @Operation(summary = "Get active consultation tax and service charge policy")
    public ResponseEntity<FeePolicyDto> activePolicy() {
        return ResponseEntity.ok(billingService.getActivePolicyDto());
    }

    @GetMapping("/payments")
    @Operation(summary = "List billing ledger entries for current user (or all for Admin) (FR-5.3)")
    public ResponseEntity<List<PaymentDto>> myPayments() {
        return ResponseEntity.ok(billingService.getMyPayments(SecurityUtils.currentUser()));
    }

    @GetMapping("/payments/{paymentId}")
    @Operation(summary = "Get invoice / payment record details")
    public ResponseEntity<PaymentDto> getPayment(@PathVariable String paymentId) {
        return ResponseEntity.ok(billingService.getPaymentAuthorized(paymentId, SecurityUtils.currentUser()));
    }

    @PostMapping("/payments/{paymentId}/checkout")
    @Operation(summary = "Process Card or UPI sandbox payment checkout and confirm consultation (FR-5.2)")
    public ResponseEntity<PaymentDto> checkout(
            @PathVariable String paymentId,
            @Valid @RequestBody CheckoutRequest request) {
        PaymentDto result = billingService.processCheckout(paymentId, request, SecurityUtils.currentUser());
        if (result.status() == PaymentStatus.FAILED) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(result);
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/payments/{paymentId}/refund")
    @Operation(summary = "Refund a paid consultation transaction (FR-5.3)")
    public ResponseEntity<PaymentDto> refund(@PathVariable String paymentId) {
        return ResponseEntity.ok(billingService.refundPayment(paymentId, SecurityUtils.currentUser()));
    }

    @GetMapping("/payments/{paymentId}/receipt")
    @Operation(summary = "Download PDF billing receipt (FR-5.3)")
    public ResponseEntity<byte[]> downloadReceipt(@PathVariable String paymentId) {
        PaymentDto dto = billingService.getPaymentAuthorized(paymentId, SecurityUtils.currentUser());
        byte[] pdf = billingService.generateReceiptPdf(paymentId, SecurityUtils.currentUser());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + dto.invoiceNumber() + "-receipt.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
