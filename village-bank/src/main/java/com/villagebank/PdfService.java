package com.villagebank;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Set;

/** Makes the passbook PDF (English text; Helvetica font has no Hindi letters). */
@Service
public class PdfService {
    static final Set<String> CREDIT = Set.of("DEPOSIT", "TRANSFER_IN", "SCHEME", "LOAN_DISBURSE", "FD_CLOSE", "INTEREST");

    public byte[] passbook(Account a, String name, java.util.List<Txn> list) {
        try {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfWriter.getInstance(doc, out);
            doc.open();
            Color orange = new Color(0xF2, 0x6B, 0x1F);
            Font h1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, orange);
            Font b = FontFactory.getFont(FontFactory.HELVETICA, 11);
            Font bb = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font th = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            Font td = FontFactory.getFont(FontFactory.HELVETICA, 9);
            doc.add(new Paragraph("Gram Bank - Passbook", h1));
            doc.add(new Paragraph("Account holder: " + name, bb));
            doc.add(new Paragraph("Account number: " + a.accountNumber + "     Type: " + a.accountType + "     Status: " + a.status, b));
            doc.add(new Paragraph("Current balance: Rs. " + a.balance + "     Printed on: " + LocalDateTime.now().toString().replace('T', ' ').substring(0, 16), b));
            doc.add(new Paragraph(" "));
            PdfPTable t = new PdfPTable(new float[]{2.4f, 2.2f, 1.8f, 1.8f, 4.4f});
            t.setWidthPercentage(100);
            for (String h : new String[]{"Date", "Type", "Amount (Rs.)", "Balance (Rs.)", "Details"}) {
                PdfPCell c = new PdfPCell(new Phrase(h, th));
                c.setBackgroundColor(orange); c.setPadding(5);
                t.addCell(c);
            }
            for (Txn x : list) {
                boolean credit = CREDIT.contains(x.type);
                String date = x.createdAt == null ? "" : x.createdAt.toString().replace('T', ' ').substring(0, 16);
                String[] cells = { date, String.valueOf(x.type), (credit ? "+" : "-") + x.amount, String.valueOf(x.balanceAfter), x.description == null ? "" : x.description };
                for (String s : cells) {
                    PdfPCell c = new PdfPCell(new Phrase(s, td));
                    c.setPadding(4);
                    t.addCell(c);
                }
            }
            doc.add(t);
            doc.close();
            return out.toByteArray();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not create the PDF");
        }
    }
}
