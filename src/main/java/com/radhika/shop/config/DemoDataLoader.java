package com.radhika.shop.config;

import com.radhika.shop.domain.Product;
import com.radhika.shop.repository.ProductRepository;
import java.math.BigDecimal;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Loads realistic sample products when started with the "demo" Spring profile. */
@Component
@Profile("demo")
@Order(2)
public class DemoDataLoader implements CommandLineRunner {

    private final ProductRepository productRepository;

    public DemoDataLoader(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void run(String... args) {
        if (productRepository.count() > 0) {
            return;
        }
        add("RICE-5KG", "Basmati Rice 5kg", "420.00", "360.00", "5.00", 40, 10);
        add("OIL-1L", "Sunflower Oil 1L", "165.00", "142.00", "5.00", 60, 15);
        add("SOAP-100G", "Bath Soap 100g", "38.00", "29.00", "18.00", 120, 30);
        add("BISC-PACK", "Cream Biscuits Pack", "30.00", "23.50", "18.00", 90, 20);
        add("MILK-500", "Toned Milk 500ml", "28.00", "25.00", "0.00", 50, 20);
        add("TEA-250G", "Tea Powder 250g", "130.00", "105.00", "5.00", 35, 10);
        add("SHAMP-180", "Shampoo 180ml", "175.00", "138.00", "18.00", 25, 8);
        add("NOTE-A4", "Notebook A4 200pg", "85.00", "62.00", "12.00", 45, 10);
    }

    private void add(String sku, String name, String price, String cost, String gst, int stock, int reorder) {
        Product p = new Product();
        p.setSku(sku);
        p.setName(name);
        p.setSellingPrice(new BigDecimal(price));
        p.setCostPrice(new BigDecimal(cost));
        p.setGstRate(new BigDecimal(gst));
        p.setStockQty(stock);
        p.setReorderLevel(reorder);
        productRepository.save(p);
    }
}
