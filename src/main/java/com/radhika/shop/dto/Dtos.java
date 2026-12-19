package com.radhika.shop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Request and response payloads, grouped in one place to keep the project easy to scan. */
public final class Dtos {
    private Dtos() { }

    // ----- auth and users -----
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }

    public record AuthResponse(String token, String role) { }

    public record CreateCashierRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72) String password) { }

    public record UserResponse(Long id, String name, String email, String role) { }

    // ----- products and stock -----
    public record ProductRequest(
        @NotBlank @Size(max = 50) String sku,
        @Size(max = 50) String barcode,
        @NotBlank @Size(max = 150) String name,
        @NotNull @DecimalMin("0.00") BigDecimal sellingPrice,
        @NotNull @DecimalMin("0.00") BigDecimal costPrice,
        @NotNull @DecimalMin("0.00") @DecimalMax("28.00") BigDecimal gstRate,
        @Min(0) int reorderLevel) { }

    public record ProductResponse(
        Long id, String sku, String barcode, String name, BigDecimal sellingPrice, BigDecimal costPrice,
        BigDecimal gstRate, int stockQty, int reorderLevel, boolean active) { }

    public record PageResult<T>(List<T> content, int page, int size, long totalElements) { }

    public record AdjustStockRequest(
        @NotNull @Min(-100000) @Max(100000) Integer delta,
        @NotBlank @Size(max = 200) String reason) { }

    public record MovementResponse(Long id, int quantityChange, String reason, Long referenceId,
                                   String note, Instant createdAt) { }

    // ----- purchases -----
    public record PurchaseItemRequest(
        @NotNull Long productId,
        @Min(1) @Max(100000) int quantity,
        @NotNull @DecimalMin("0.00") BigDecimal unitCost) { }

    public record PurchaseRequest(
        @NotBlank @Size(max = 150) String supplier,
        @NotEmpty List<@Valid PurchaseItemRequest> items) { }

    public record PurchaseResponse(Long id, String supplier, BigDecimal total, Instant createdAt) { }

    // ----- sales -----
    public record SaleItemRequest(@NotNull Long productId, @Min(1) @Max(10000) int quantity) { }

    public record SaleRequest(
        @Size(max = 100) String customerName,
        @NotEmpty List<@Valid SaleItemRequest> items) { }

    public record SaleItemResponse(
        String sku, String name, int quantity, BigDecimal unitPrice, BigDecimal gstRate,
        BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal lineTotal) { }

    public record SaleResponse(
        Long id, String invoiceNo, String customerName, BigDecimal subtotal, BigDecimal cgst,
        BigDecimal sgst, BigDecimal total, Instant createdAt, List<SaleItemResponse> items) { }

    // ----- reports -----
    public record TopProduct(String name, long quantitySold) { }

    public record SalesReport(
        LocalDate from, LocalDate to, long invoices, BigDecimal sales, BigDecimal gstCollected,
        BigDecimal grandTotal, BigDecimal costOfGoods, BigDecimal profit, List<TopProduct> topProducts) { }
}
