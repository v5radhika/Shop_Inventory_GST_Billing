package com.radhika.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.radhika.shop.domain.Product;
import com.radhika.shop.domain.Role;
import com.radhika.shop.domain.Sale;
import com.radhika.shop.domain.User;
import com.radhika.shop.dto.Dtos.SaleItemRequest;
import com.radhika.shop.dto.Dtos.SaleRequest;
import com.radhika.shop.dto.Dtos.SaleResponse;
import com.radhika.shop.event.LowStockEvent;
import com.radhika.shop.exception.ConflictException;
import com.radhika.shop.repository.ProductRepository;
import com.radhika.shop.repository.SaleRepository;
import com.radhika.shop.repository.StockMovementRepository;
import com.radhika.shop.repository.UserRepository;
import com.radhika.shop.service.SaleService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class SaleServiceTest {

    @Mock SaleRepository saleRepository;
    @Mock ProductRepository productRepository;
    @Mock StockMovementRepository movementRepository;
    @Mock UserRepository userRepository;
    @Mock ApplicationEventPublisher eventPublisher;

    SaleService service;
    User cashier;
    Product soap;

    @BeforeEach
    void setUp() {
        service = new SaleService(saleRepository, productRepository, movementRepository,
            userRepository, eventPublisher);

        cashier = new User();
        cashier.setId(1L);
        cashier.setName("Kiran");
        cashier.setEmail("kiran@shop.local");
        cashier.setRole(Role.CASHIER);

        soap = new Product();
        soap.setId(10L);
        soap.setSku("SOAP-100G");
        soap.setName("Bath Soap 100g");
        soap.setSellingPrice(new BigDecimal("38.00"));
        soap.setCostPrice(new BigDecimal("29.00"));
        soap.setGstRate(new BigDecimal("18.00"));
        soap.setStockQty(10);
        soap.setReorderLevel(5);
        soap.setActive(true);
    }

    private void stubCommonLookups() {
        when(userRepository.findByEmail("kiran@shop.local")).thenReturn(Optional.of(cashier));
        when(productRepository.findAllForUpdate(any())).thenReturn(List.of(soap));
    }

    @Test
    void sellsItemsReducesStockAndComputesGst() {
        stubCommonLookups();
        when(saleRepository.nextInvoiceNumber()).thenReturn(1L);
        when(saleRepository.saveAndFlush(any(Sale.class))).thenAnswer(i -> i.getArgument(0));

        SaleResponse response = service.createSale("kiran@shop.local", null,
            new SaleRequest("Asha", List.of(new SaleItemRequest(10L, 3))));

        assertEquals("INV-000001", response.invoiceNo());
        assertEquals(new BigDecimal("114.00"), response.subtotal());   // 3 x 38.00
        assertEquals(new BigDecimal("20.52"), response.cgst().add(response.sgst())); // 18% of 114.00
        assertEquals(new BigDecimal("134.52"), response.total());
        assertEquals(7, soap.getStockQty());
        verify(movementRepository).saveAll(any());
    }

    @Test
    void rejectsSaleWhenStockIsInsufficient() {
        stubCommonLookups();

        assertThrows(ConflictException.class, () -> service.createSale("kiran@shop.local", null,
            new SaleRequest(null, List.of(new SaleItemRequest(10L, 11)))));

        assertEquals(10, soap.getStockQty());
        verify(saleRepository, never()).saveAndFlush(any());
    }

    @Test
    void mergesRepeatedLinesForTheSameProductBeforeCheckingStock() {
        stubCommonLookups();

        // 6 + 6 = 12 requested, only 10 in stock
        assertThrows(ConflictException.class, () -> service.createSale("kiran@shop.local", null,
            new SaleRequest(null, List.of(new SaleItemRequest(10L, 6), new SaleItemRequest(10L, 6)))));
    }

    @Test
    void publishesLowStockEventWhenStockFallsToReorderLevel() {
        stubCommonLookups();
        when(saleRepository.nextInvoiceNumber()).thenReturn(2L);
        when(saleRepository.saveAndFlush(any(Sale.class))).thenAnswer(i -> i.getArgument(0));

        service.createSale("kiran@shop.local", null,
            new SaleRequest(null, List.of(new SaleItemRequest(10L, 5)))); // 10 - 5 = 5 = reorder level

        verify(eventPublisher).publishEvent(any(LowStockEvent.class));
    }

    @Test
    void repeatedIdempotencyKeyReturnsTheExistingSaleWithoutSellingAgain() {
        Sale existing = new Sale();
        existing.setInvoiceNo("INV-000007");
        existing.setSubtotal(new BigDecimal("38.00"));
        existing.setCgst(new BigDecimal("3.42"));
        existing.setSgst(new BigDecimal("3.42"));
        existing.setTotal(new BigDecimal("44.84"));
        when(saleRepository.findByIdempotencyKey("abc-123")).thenReturn(Optional.of(existing));

        SaleResponse response = service.createSale("kiran@shop.local", "abc-123",
            new SaleRequest(null, List.of(new SaleItemRequest(10L, 1))));

        assertEquals("INV-000007", response.invoiceNo());
        verify(saleRepository, never()).saveAndFlush(any());
        verify(productRepository, never()).findAllForUpdate(any());
    }
}
