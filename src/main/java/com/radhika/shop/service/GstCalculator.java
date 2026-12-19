package com.radhika.shop.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * GST for one invoice line. Prices are tax-exclusive and the sale is intra-state, so the tax is split
 * equally into CGST and SGST. All money is BigDecimal rounded HALF_UP to 2 places; never use double.
 */
public final class GstCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWO = new BigDecimal("2");

    private GstCalculator() { }

    public record LineTax(BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal total) { }

    public static LineTax calculate(BigDecimal unitPrice, int quantity, BigDecimal gstRatePercent) {
        BigDecimal taxable = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gst = taxable.multiply(gstRatePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal cgst = gst.divide(TWO, 2, RoundingMode.HALF_UP);
        BigDecimal sgst = gst.subtract(cgst); // guarantees cgst + sgst == gst exactly
        return new LineTax(taxable, cgst, sgst, taxable.add(gst));
    }
}
