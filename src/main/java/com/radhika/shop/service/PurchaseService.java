package com.radhika.shop.service;

import com.radhika.shop.domain.MovementReason;
import com.radhika.shop.domain.Product;
import com.radhika.shop.domain.Purchase;
import com.radhika.shop.domain.PurchaseItem;
import com.radhika.shop.domain.StockMovement;
import com.radhika.shop.domain.User;
import com.radhika.shop.dto.Dtos.PurchaseItemRequest;
import com.radhika.shop.dto.Dtos.PurchaseRequest;
import com.radhika.shop.dto.Dtos.PurchaseResponse;
import com.radhika.shop.exception.NotFoundException;
import com.radhika.shop.repository.ProductRepository;
import com.radhika.shop.repository.PurchaseRepository;
import com.radhika.shop.repository.StockMovementRepository;
import com.radhika.shop.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final UserRepository userRepository;

    public PurchaseService(PurchaseRepository purchaseRepository, ProductRepository productRepository,
                           StockMovementRepository movementRepository, UserRepository userRepository) {
        this.purchaseRepository = purchaseRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.userRepository = userRepository;
    }

    /** Receives stock from a supplier: raises stock, updates the weighted-average cost, writes the ledger. */
    @Transactional
    public PurchaseResponse record(String ownerEmail, PurchaseRequest request) {
        User owner = userRepository.findByEmail(ownerEmail).orElseThrow();
        Set<Long> ids = request.items().stream().map(PurchaseItemRequest::productId).collect(Collectors.toSet());
        Map<Long, Product> products = new HashMap<>();
        for (Product p : productRepository.findAllForUpdate(ids)) {
            products.put(p.getId(), p);
        }
        if (products.size() != ids.size()) {
            throw new NotFoundException("One or more products not found");
        }

        Purchase purchase = new Purchase();
        purchase.setSupplier(request.supplier().trim());
        purchase.setCreatedBy(owner);
        BigDecimal total = BigDecimal.ZERO;
        List<Object[]> pendingMovements = new ArrayList<>();

        for (PurchaseItemRequest line : request.items()) {
            Product p = products.get(line.productId());
            int oldQty = p.getStockQty();
            int newQty = oldQty + line.quantity();
            BigDecimal oldValue = p.getCostPrice().multiply(BigDecimal.valueOf(oldQty));
            BigDecimal addedValue = line.unitCost().multiply(BigDecimal.valueOf(line.quantity()));
            p.setCostPrice(oldValue.add(addedValue).divide(BigDecimal.valueOf(newQty), 2, RoundingMode.HALF_UP));
            p.setStockQty(newQty);

            PurchaseItem item = new PurchaseItem();
            item.setPurchase(purchase);
            item.setProduct(p);
            item.setQuantity(line.quantity());
            item.setUnitCost(line.unitCost());
            purchase.getItems().add(item);
            total = total.add(addedValue);
            pendingMovements.add(new Object[] {p, line.quantity()});
        }
        purchase.setTotal(total.setScale(2, RoundingMode.HALF_UP));
        Purchase saved = purchaseRepository.saveAndFlush(purchase);

        List<StockMovement> movements = new ArrayList<>();
        for (Object[] m : pendingMovements) {
            movements.add(StockMovement.of((Product) m[0], (Integer) m[1], MovementReason.PURCHASE,
                saved.getId(), saved.getSupplier()));
        }
        movementRepository.saveAll(movements);
        return new PurchaseResponse(saved.getId(), saved.getSupplier(), saved.getTotal(), saved.getCreatedAt());
    }
}
