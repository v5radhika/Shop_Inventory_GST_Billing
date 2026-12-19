package com.radhika.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.radhika.shop.service.GstCalculator;
import com.radhika.shop.service.GstCalculator.LineTax;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class GstCalculatorTest {

    @Test
    void calculatesEighteenPercentOnTwoUnits() {
        LineTax t = GstCalculator.calculate(new BigDecimal("100.00"), 2, new BigDecimal("18.00"));
        assertEquals(new BigDecimal("200.00"), t.taxable());
        assertEquals(new BigDecimal("18.00"), t.cgst());
        assertEquals(new BigDecimal("18.00"), t.sgst());
        assertEquals(new BigDecimal("236.00"), t.total());
    }

    @Test
    void cgstPlusSgstAlwaysEqualsTotalGstEvenWhenOddPaise() {
        // taxable 10.10, GST 5% = 0.505 -> 0.51; halves must still add up to 0.51
        LineTax t = GstCalculator.calculate(new BigDecimal("10.10"), 1, new BigDecimal("5.00"));
        assertEquals(new BigDecimal("0.51"), t.cgst().add(t.sgst()));
        assertEquals(new BigDecimal("10.61"), t.total());
    }

    @Test
    void zeroRatedItemHasNoTax() {
        LineTax t = GstCalculator.calculate(new BigDecimal("28.00"), 3, new BigDecimal("0.00"));
        assertEquals(new BigDecimal("84.00"), t.taxable());
        assertEquals(new BigDecimal("0.00"), t.cgst().add(t.sgst()));
        assertEquals(new BigDecimal("84.00"), t.total());
    }
}
