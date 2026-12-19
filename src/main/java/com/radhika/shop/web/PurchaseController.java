package com.radhika.shop.web;

import com.radhika.shop.dto.Dtos.PurchaseRequest;
import com.radhika.shop.dto.Dtos.PurchaseResponse;
import com.radhika.shop.service.PurchaseService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/purchases")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseResponse record(Principal principal, @Valid @RequestBody PurchaseRequest request) {
        return purchaseService.record(principal.getName(), request);
    }
}
