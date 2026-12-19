package com.radhika.shop.web;

import com.radhika.shop.dto.Dtos.AdjustStockRequest;
import com.radhika.shop.dto.Dtos.MovementResponse;
import com.radhika.shop.dto.Dtos.PageResult;
import com.radhika.shop.dto.Dtos.ProductRequest;
import com.radhika.shop.dto.Dtos.ProductResponse;
import com.radhika.shop.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public PageResult<ProductResponse> search(@RequestParam(required = false) String q,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return productService.search(q, page, size);
    }

    @GetMapping("/low-stock")
    public List<ProductResponse> lowStock() {
        return productService.lowStock();
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable Long id) {
        return productService.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return productService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('OWNER')")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @PostMapping("/{id}/adjust")
    @PreAuthorize("hasRole('OWNER')")
    public ProductResponse adjust(@PathVariable Long id, @Valid @RequestBody AdjustStockRequest request) {
        return productService.adjustStock(id, request);
    }

    @GetMapping("/{id}/movements")
    @PreAuthorize("hasRole('OWNER')")
    public List<MovementResponse> movements(@PathVariable Long id) {
        return productService.movements(id);
    }
}
