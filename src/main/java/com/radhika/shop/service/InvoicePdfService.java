package com.radhika.shop.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.radhika.shop.config.ShopProperties;
import com.radhika.shop.domain.Sale;
import com.radhika.shop.domain.SaleItem;
import com.radhika.shop.exception.NotFoundException;
import com.radhika.shop.repository.SaleRepository;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoicePdfService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final SaleRepository saleRepository;
    private final ShopProperties shop;

    public InvoicePdfService(SaleRepository saleRepository, ShopProperties shop) {
        this.saleRepository = saleRepository;
        this.shop = shop;
    }

    @Transactional(readOnly = true)
    public byte[] render(Long saleId) {
        Sale sale = saleRepository.findDetailedById(saleId)
            .orElseThrow(() -> new NotFoundException("Sale not found"));

        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            document.add(new Paragraph(shop.name(), title));
            document.add(new Paragraph(shop.address(), normal));
            document.add(new Paragraph("GSTIN: " + shop.gstin(), normal));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("TAX INVOICE", bold));
            document.add(new Paragraph("Invoice no: " + sale.getInvoiceNo(), normal));
            document.add(new Paragraph("Date: " + DATE_TIME.format(
                sale.getCreatedAt().atZone(ZoneId.of(shop.timezone()))), normal));
            if (sale.getCustomerName() != null) {
                document.add(new Paragraph("Customer: " + sale.getCustomerName(), normal));
            }
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[] {4f, 1f, 1.8f, 1.3f, 1.8f, 1.8f});
            table.setWidthPercentage(100);
            for (String h : new String[] {"Item", "Qty", "Rate", "GST %", "Taxable", "Total"}) {
                table.addCell(cell(h, bold, h.equals("Item") ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT));
            }
            for (SaleItem i : sale.getItems()) {
                table.addCell(cell(i.getProduct().getName(), normal, Element.ALIGN_LEFT));
                table.addCell(cell(String.valueOf(i.getQuantity()), normal, Element.ALIGN_RIGHT));
                table.addCell(cell(money(i.getUnitPrice()), normal, Element.ALIGN_RIGHT));
                table.addCell(cell(i.getGstRate().stripTrailingZeros().toPlainString(), normal, Element.ALIGN_RIGHT));
                table.addCell(cell(money(i.getTaxable()), normal, Element.ALIGN_RIGHT));
                table.addCell(cell(money(i.getLineTotal()), normal, Element.ALIGN_RIGHT));
            }
            document.add(table);

            document.add(new Paragraph(" "));
            document.add(right("Subtotal: Rs. " + money(sale.getSubtotal()), normal));
            document.add(right("CGST: Rs. " + money(sale.getCgst()), normal));
            document.add(right("SGST: Rs. " + money(sale.getSgst()), normal));
            document.add(right("Total: Rs. " + money(sale.getTotal()), bold));
            document.close();
        } catch (DocumentException ex) {
            throw new IllegalStateException("Could not generate invoice PDF", ex);
        }
        return out.toByteArray();
    }

    private static PdfPCell cell(String text, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setHorizontalAlignment(align);
        c.setPadding(4);
        return c;
    }

    private static Paragraph right(String text, Font font) {
        Paragraph p = new Paragraph(text, font);
        p.setAlignment(Element.ALIGN_RIGHT);
        return p;
    }

    private static String money(BigDecimal value) {
        return value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}
