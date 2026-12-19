package com.radhika.shop.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One row per change to a product's stock. Positive = stock in, negative = stock out. */
@Entity
@Table(name = "stock_movements")
@Getter
@Setter
@NoArgsConstructor
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "quantity_change", nullable = false)
    private int quantityChange;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementReason reason;

    @Column(name = "reference_id")
    private Long referenceId;

    @Column(length = 200)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public static StockMovement of(Product product, int change, MovementReason reason, Long referenceId, String note) {
        StockMovement m = new StockMovement();
        m.setProduct(product);
        m.setQuantityChange(change);
        m.setReason(reason);
        m.setReferenceId(referenceId);
        m.setNote(note);
        return m;
    }
}
