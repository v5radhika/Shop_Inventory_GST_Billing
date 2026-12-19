package com.radhika.shop.service;

import com.radhika.shop.domain.MovementReason;
import com.radhika.shop.domain.Product;
import com.radhika.shop.domain.Sale;
import com.radhika.shop.domain.SaleItem;
import com.radhika.shop.domain.StockMovement;
import com.radhika.shop.domain.User;
import com.radhika.shop.dto.Dtos.SaleItemRequest;
import com.radhika.shop.dto.Dtos.SaleItemResponse;
import com.radhika.shop.dto.Dtos.SaleRequest;
import com.radhika.shop.dto.Dtos.SaleResponse;
import com.radhika.shop.event.LowStockEvent;
import com.radhika.shop.exception.BadRequestException;
import com.radhika.shop.exception.ConflictException;
import com.radhika.shop.exception.NotFoundException;
import com.radhika.shop.repository.ProductRepository;
import com.radhika.shop.repository.SaleRepository;
import com.radhika.shop.repository.StockMovementRepository;
import com.radhika.shop.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    public SaleService(SaleRepository saleRepository, ProductRepository productRepository,
                       StockMovementRepository movementRepository, UserRepository userRepository,
                       ApplicationEventPublisher eventPublisher) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Checkout in one transaction. Oversell protection has two layers: the product rows are locked
     * (ordered by id, so no deadlocks) before stock is checked, and the database has a CHECK
     * (stock_qty >= 0) as the last line of defence. A client-supplied Idempotency-Key makes retries safe.
     */
    @Transactional
    public SaleResponse createSale(String cashierEmail, String idempotencyKey, SaleRequest request) {
        String key = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
        if (key != null) {
            Optional<Sale> existing = saleRepository.findByIdempotencyKey(key);
            if (existing.isPresent()) {
                return toResponse(existing.get());
            }
        }

        User cashier = userRepository.findByEmail(cashierEmail)
            .orElseThrow(() -> new NotFoundException("User not found"));

        // Merge repeated lines for the same product; TreeMap keeps ids sorted.
        Map<Long, Integer> wanted = new TreeMap<>();
        for (SaleItemRequest line : request.items()) {
            wanted.merge(line.productId(), line.quantity(), Integer::sum);
        }
        List<Product> products = productRepository.findAllForUpdate(wanted.keySet());
        if (products.size() != wanted.size()) {
            throw new NotFoundException("One or more products not found");
        }

        Sale sale = new Sale();
        sale.setCustomerName(request.customerName() == null || request.customerName().isBlank()
            ? null : request.customerName().trim());
        sale.setIdempotencyKey(key);
        sale.setCreatedBy(cashier);

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal cgst = BigDecimal.ZERO;
        BigDecimal sgst = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal cost = BigDecimal.ZERO;
        List<LowStockEvent> lowStock = new ArrayList<>();

        for (Product p : products) {
            int qty = wanted.get(p.getId());
            if (!p.isActive()) {
                throw new BadRequestException("Product " + p.getSku() + " is not available for sale");
            }
            if (p.getStockQty() < qty) {
                throw new ConflictException("Insufficient stock for " + p.getSku()
                    + ": available " + p.getStockQty() + ", requested " + qty);
            }
            GstCalculator.LineTax tax = GstCalculator.calculate(p.getSellingPrice(), qty, p.getGstRate());

            SaleItem item = new SaleItem();
            item.setSale(sale);
            item.setProduct(p);
            item.setQuantity(qty);
            item.setUnitPrice(p.getSellingPrice());
            item.setCostPrice(p.getCostPrice());
            item.setGstRate(p.getGstRate());
            item.setTaxable(tax.taxable());
            item.setCgst(tax.cgst());
            item.setSgst(tax.sgst());
            item.setLineTotal(tax.total());
            sale.getItems().add(item);

            subtotal = subtotal.add(tax.taxable());
            cgst = cgst.add(tax.cgst());
            sgst = sgst.add(tax.sgst());
            total = total.add(tax.total());
            cost = cost.add(p.getCostPrice().multiply(BigDecimal.valueOf(qty)));

            p.setStockQty(p.getStockQty() - qty);
            if (p.getStockQty() <= p.getReorderLevel()) {
                lowStock.add(new LowStockEvent(p.getId(), p.getSku(), p.getName(),
                    p.getStockQty(), p.getReorderLevel()));
            }
        }

        sale.setSubtotal(subtotal);
        sale.setCgst(cgst);
        sale.setSgst(sgst);
        sale.setTotal(total);
        sale.setCostTotal(cost.setScale(2, RoundingMode.HALF_UP));
        sale.setInvoiceNo(String.format("INV-%06d", saleRepository.nextInvoiceNumber()));

        Sale saved;
        try {
            saved = saleRepository.saveAndFlush(sale);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Duplicate request: this sale was already submitted");
        }

        List<StockMovement> movements = new ArrayList<>();
        for (Product p : products) {
            movements.add(StockMovement.of(p, -wanted.get(p.getId()), MovementReason.SALE,
                saved.getId(), saved.getInvoiceNo()));
        }
        movementRepository.saveAll(movements);
        lowStock.forEach(e -> eventPublisher.publishEvent((Object) e));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public SaleResponse get(Long id) {
        return saleRepository.findDetailedById(id).map(SaleService::toResponse)
            .orElseThrow(() -> new NotFoundException("Sale not found"));
    }

    static SaleResponse toResponse(Sale s) {
        List<SaleItemResponse> items = s.getItems().stream()
            .map(i -> new SaleItemResponse(i.getProduct().getSku(), i.getProduct().getName(), i.getQuantity(),
                i.getUnitPrice(), i.getGstRate(), i.getTaxable(), i.getCgst(), i.getSgst(), i.getLineTotal()))
            .toList();
        return new SaleResponse(s.getId(), s.getInvoiceNo(), s.getCustomerName(), s.getSubtotal(), s.getCgst(),
            s.getSgst(), s.getTotal(), s.getCreatedAt(), items);
    }
}
