package com.radhika.shop.web;

import com.radhika.shop.dto.Dtos.SaleRequest;
import com.radhika.shop.dto.Dtos.SaleResponse;
import com.radhika.shop.service.InvoicePdfService;
import com.radhika.shop.service.SaleService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    private final SaleService saleService;
    private final InvoicePdfService invoicePdfService;

    public SaleController(SaleService saleService, InvoicePdfService invoicePdfService) {
        this.saleService = saleService;
        this.invoicePdfService = invoicePdfService;
    }

    /** Send an Idempotency-Key header (any unique string) so a retried request cannot create two sales. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse create(Principal principal,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                               @Valid @RequestBody SaleRequest request) {
        return saleService.createSale(principal.getName(), idempotencyKey, request);
    }

    @GetMapping("/{id}")
    public SaleResponse get(@PathVariable Long id) {
        return saleService.get(id);
    }

    @GetMapping("/{id}/invoice.pdf")
    public ResponseEntity<byte[]> invoice(@PathVariable Long id) {
        byte[] pdf = invoicePdfService.render(id);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=invoice-" + id + ".pdf")
            .body(pdf);
    }
}
