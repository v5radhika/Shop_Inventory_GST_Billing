package com.radhika.shop.repository;

import com.radhika.shop.domain.Sale;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    Optional<Sale> findByIdempotencyKey(String idempotencyKey);

    @Query(value = "select nextval('invoice_seq')", nativeQuery = true)
    Long nextInvoiceNumber();

    @Query("""
        select s from Sale s
        left join fetch s.items i
        left join fetch i.product
        where s.id = :id
        """)
    Optional<Sale> findDetailedById(@Param("id") Long id);

    @Query("select count(s) from Sale s where s.createdAt >= :from and s.createdAt < :to")
    long countBetween(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select coalesce(sum(s.subtotal), 0) from Sale s where s.createdAt >= :from and s.createdAt < :to")
    BigDecimal sumSubtotal(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select coalesce(sum(s.cgst + s.sgst), 0) from Sale s where s.createdAt >= :from and s.createdAt < :to")
    BigDecimal sumTax(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select coalesce(sum(s.total), 0) from Sale s where s.createdAt >= :from and s.createdAt < :to")
    BigDecimal sumTotal(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select coalesce(sum(s.costTotal), 0) from Sale s where s.createdAt >= :from and s.createdAt < :to")
    BigDecimal sumCost(@Param("from") Instant from, @Param("to") Instant to);

    @Query("""
        select i.product.name, sum(i.quantity) from SaleItem i
        where i.sale.createdAt >= :from and i.sale.createdAt < :to
        group by i.product.name
        order by sum(i.quantity) desc
        """)
    List<Object[]> topProducts(@Param("from") Instant from, @Param("to") Instant to, Pageable pageable);
}
