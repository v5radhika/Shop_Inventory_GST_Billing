package com.radhika.shop.service;

import com.radhika.shop.config.ShopProperties;
import com.radhika.shop.dto.Dtos.SalesReport;
import com.radhika.shop.dto.Dtos.TopProduct;
import com.radhika.shop.exception.BadRequestException;
import com.radhika.shop.repository.SaleRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final SaleRepository saleRepository;
    private final ShopProperties properties;

    public ReportService(SaleRepository saleRepository, ShopProperties properties) {
        this.saleRepository = saleRepository;
        this.properties = properties;
    }

    /** Sales, GST collected and profit for an inclusive range of shop-local dates. */
    @Transactional(readOnly = true)
    public SalesReport sales(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BadRequestException("'to' must not be before 'from'");
        }
        if (ChronoUnit.DAYS.between(from, to) > 366) {
            throw new BadRequestException("Report range must be at most 366 days");
        }
        ZoneId zone = ZoneId.of(properties.timezone());
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();

        BigDecimal sales = saleRepository.sumSubtotal(start, end);
        BigDecimal cost = saleRepository.sumCost(start, end);
        List<TopProduct> top = saleRepository.topProducts(start, end, PageRequest.of(0, 5)).stream()
            .map(r -> new TopProduct((String) r[0], ((Number) r[1]).longValue()))
            .toList();

        return new SalesReport(from, to, saleRepository.countBetween(start, end), sales,
            saleRepository.sumTax(start, end), saleRepository.sumTotal(start, end), cost,
            sales.subtract(cost), top);
    }
}
