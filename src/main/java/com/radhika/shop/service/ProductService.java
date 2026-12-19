package com.radhika.shop.service;

import com.radhika.shop.domain.MovementReason;
import com.radhika.shop.domain.Product;
import com.radhika.shop.domain.StockMovement;
import com.radhika.shop.dto.Dtos.AdjustStockRequest;
import com.radhika.shop.dto.Dtos.MovementResponse;
import com.radhika.shop.dto.Dtos.PageResult;
import com.radhika.shop.dto.Dtos.ProductRequest;
import com.radhika.shop.dto.Dtos.ProductResponse;
import com.radhika.shop.exception.BadRequestException;
import com.radhika.shop.exception.ConflictException;
import com.radhika.shop.exception.NotFoundException;
import com.radhika.shop.repository.ProductRepository;
import com.radhika.shop.repository.StockMovementRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;

    public ProductService(ProductRepository productRepository, StockMovementRepository movementRepository) {
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        String sku = request.sku().trim().toUpperCase();
        String barcode = blankToNull(request.barcode());
        if (productRepository.existsBySku(sku)) {
            throw new ConflictException("SKU already exists");
        }
        if (barcode != null && productRepository.existsByBarcode(barcode)) {
            throw new ConflictException("Barcode already exists");
        }
        Product p = new Product();
        apply(p, request, sku, barcode);
        return toResponse(productRepository.save(p));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product p = productRepository.findById(id).orElseThrow(() -> new NotFoundException("Product not found"));
        String sku = request.sku().trim().toUpperCase();
        String barcode = blankToNull(request.barcode());
        if (!sku.equals(p.getSku()) && productRepository.existsBySku(sku)) {
            throw new ConflictException("SKU already exists");
        }
        if (barcode != null && !barcode.equals(p.getBarcode()) && productRepository.existsByBarcode(barcode)) {
            throw new ConflictException("Barcode already exists");
        }
        apply(p, request, sku, barcode);
        return toResponse(p);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return productRepository.findById(id).map(ProductService::toResponse)
            .orElseThrow(() -> new NotFoundException("Product not found"));
    }

    @Transactional(readOnly = true)
    public PageResult<ProductResponse> search(String query, int page, int size) {
        String q = query == null ? "" : query.trim();
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("name"));
        Page<Product> result = productRepository
            .findBySkuContainingIgnoreCaseOrNameContainingIgnoreCase(q, q, pageable);
        return new PageResult<>(result.getContent().stream().map(ProductService::toResponse).toList(),
            result.getNumber(), result.getSize(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> lowStock() {
        return productRepository.findLowStock().stream().map(ProductService::toResponse).toList();
    }

    /** Manual stock correction (damage, theft, count mismatch). Always leaves a ledger row with the reason. */
    @Transactional
    public ProductResponse adjustStock(Long id, AdjustStockRequest request) {
        Product p = productRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new NotFoundException("Product not found"));
        int delta = request.delta();
        if (delta == 0) {
            throw new BadRequestException("delta must not be zero");
        }
        int newQty = p.getStockQty() + delta;
        if (newQty < 0) {
            throw new BadRequestException("Adjustment would make stock negative (current " + p.getStockQty() + ")");
        }
        p.setStockQty(newQty);
        movementRepository.save(StockMovement.of(p, delta, MovementReason.ADJUSTMENT, null, request.reason()));
        return toResponse(p);
    }

    @Transactional(readOnly = true)
    public List<MovementResponse> movements(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new NotFoundException("Product not found");
        }
        return movementRepository.findByProductIdOrderByCreatedAtDesc(productId, PageRequest.of(0, 50)).stream()
            .map(m -> new MovementResponse(m.getId(), m.getQuantityChange(), m.getReason().name(),
                m.getReferenceId(), m.getNote(), m.getCreatedAt()))
            .toList();
    }

    private static void apply(Product p, ProductRequest r, String sku, String barcode) {
        p.setSku(sku);
        p.setBarcode(barcode);
        p.setName(r.name().trim());
        p.setSellingPrice(r.sellingPrice());
        p.setCostPrice(r.costPrice());
        p.setGstRate(r.gstRate());
        p.setReorderLevel(r.reorderLevel());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static ProductResponse toResponse(Product p) {
        return new ProductResponse(p.getId(), p.getSku(), p.getBarcode(), p.getName(), p.getSellingPrice(),
            p.getCostPrice(), p.getGstRate(), p.getStockQty(), p.getReorderLevel(), p.isActive());
    }
}
