package com.thc.common;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.thc.billing.Payment;
import com.thc.prescription.Prescription;
import com.thc.prescription.PrescriptionMedication;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class PdfExportService {

    private static final Color BRAND_TEAL = new Color(15, 118, 110);
    private static final Color SLATE_MUTED = new Color(100, 116, 139);
    private static final Color ROW_ALT = new Color(248, 250, 252);
    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm z").withZone(ZoneId.of("Asia/Kolkata"));

    public byte[] generatePrescriptionPdf(Prescription rx) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(doc, out);
        doc.open();

        addHeader(doc, "DIGITAL PRESCRIPTION SUMMARY", "Prescription No: " + rx.getPrescriptionNumber());

        PdfPTable meta = new PdfPTable(2);
        meta.setWidthPercentage(100);
        meta.setSpacingBefore(10);
        meta.setSpacingAfter(12);
        addMetaCell(meta, "Patient", rx.getPatient().getUser().getFullName() + " (" + rx.getPatient().getUser().getEmail() + ")");
        addMetaCell(meta, "Issued At", TS_FMT.format(rx.getIssuedAt()));
        addMetaCell(meta, "Doctor", rx.getDoctor().getUser().getFullName() + " — " + rx.getDoctor().getSpecialization());
        addMetaCell(meta, "Medical License", rx.getDoctor().getMedicalLicenseId());
        addMetaCell(meta, "Appointment Code", rx.getAppointment().getAppointmentCode());
        addMetaCell(meta, "Valid Until", rx.getValidUntil() != null ? rx.getValidUntil().toString() : "As directed");
        doc.add(meta);

        addSectionTitle(doc, "Diagnosis & Clinical Notes");
        doc.add(new Paragraph(rx.getDiagnosisNotes(), FontFactory.getFont(FontFactory.HELVETICA, 10)));

        addSectionTitle(doc, "Prescribed Medications");
        PdfPTable table = new PdfPTable(new float[]{2.5f, 1.5f, 1.8f, 1.4f, 2.5f});
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        addTableHeader(table, "Medication", "Dosage", "Frequency", "Duration", "Instructions");
        int idx = 0;
        for (PrescriptionMedication med : rx.getMedications()) {
            Color bg = (idx++ % 2 == 1) ? ROW_ALT : Color.WHITE;
            addBodyCell(table, med.getDrugName(), bg);
            addBodyCell(table, med.getDosage(), bg);
            addBodyCell(table, med.getFrequency(), bg);
            addBodyCell(table, med.getDuration(), bg);
            addBodyCell(table, med.getInstructions() != null ? med.getInstructions() : "-", bg);
        }
        doc.add(table);

        if (rx.getAdvice() != null && !rx.getAdvice().isBlank()) {
            addSectionTitle(doc, "Doctor's Advice & Follow-up");
            doc.add(new Paragraph(rx.getAdvice(), FontFactory.getFont(FontFactory.HELVETICA, 10)));
        }

        addFooter(doc, "Electronically signed via Tele Health Connect (Project J23). Keep for medical records.");
        doc.close();
        return out.toByteArray();
    }

    public byte[] generateReceiptPdf(Payment p) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(doc, out);
        doc.open();

        addHeader(doc, "CONSULTATION PAYMENT RECEIPT", "Invoice No: " + p.getInvoiceNumber());

        var appt = p.getAppointment();
        PdfPTable meta = new PdfPTable(2);
        meta.setWidthPercentage(100);
        meta.setSpacingBefore(10);
        meta.setSpacingAfter(12);
        addMetaCell(meta, "Patient", p.getPatient().getUser().getFullName());
        addMetaCell(meta, "Payment Status", p.getStatus().name());
        addMetaCell(meta, "Doctor", appt.getDoctor().getUser().getFullName() + " (" + appt.getDoctor().getSpecialization() + ")");
        addMetaCell(meta, "Appointment Code", appt.getAppointmentCode());
        addMetaCell(meta, "Payment Method", p.getPaymentMethod() != null ? p.getPaymentMethod().name() : "Pending");
        addMetaCell(meta, "Account / Handle", p.getMaskedPaymentAccount() != null ? p.getMaskedPaymentAccount() : "-");
        addMetaCell(meta, "Transaction Ref", p.getTransactionRefId() != null ? p.getTransactionRefId() : "-");
        addMetaCell(meta, "Paid At", p.getPaidAt() != null ? TS_FMT.format(p.getPaidAt()) : "-");
        doc.add(meta);

        addSectionTitle(doc, "Fee Breakdown (" + p.getCurrency() + ")");
        PdfPTable table = new PdfPTable(new float[]{3.5f, 1.5f});
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        addTableHeader(table, "Line Item", "Amount (" + p.getCurrency() + ")");
        addBodyCell(table, "Consultation Base Fee", Color.WHITE);
        addBodyCell(table, p.getBaseFee().toPlainString(), Color.WHITE);
        addBodyCell(table, "Applicable Tax / GST", ROW_ALT);
        addBodyCell(table, p.getTaxAmount().toPlainString(), ROW_ALT);
        addBodyCell(table, "Platform Service Charge", Color.WHITE);
        addBodyCell(table, p.getServiceCharge().toPlainString(), Color.WHITE);
        addBodyCell(table, "TOTAL AMOUNT", new Color(213, 242, 234));
        addBodyCell(table, p.getCurrency() + " " + p.getTotalAmount().toPlainString(), new Color(213, 242, 234));
        doc.add(table);

        addFooter(doc, "Generated by Tele Health Connect (Project J23) Billing Ledger.");
        doc.close();
        return out.toByteArray();
    }

    private void addHeader(Document doc, String title, String subtitle) {
        Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, BRAND_TEAL);
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, SLATE_MUTED);
        Paragraph brand = new Paragraph("Tele Health Connect (J23) — " + title, brandFont);
        Paragraph sub = new Paragraph(subtitle, subFont);
        sub.setSpacingAfter(8);
        doc.add(brand);
        doc.add(sub);
    }

    private void addSectionTitle(Document doc, String title) {
        Font secFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, BRAND_TEAL);
        Paragraph p = new Paragraph(title, secFont);
        p.setSpacingBefore(10);
        p.setSpacingAfter(4);
        doc.add(p);
    }

    private void addMetaCell(PdfPTable table, String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setPadding(6);
        cell.setBorderColor(new Color(226, 232, 240));
        Phrase phrase = new Phrase();
        phrase.add(new Chunk(label + ": ", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, SLATE_MUTED)));
        phrase.add(new Chunk(value != null ? value : "-", FontFactory.getFont(FontFactory.HELVETICA, 9)));
        cell.setPhrase(phrase);
        table.addCell(cell);
    }

    private void addTableHeader(PdfPTable table, String... headers) {
        Font hFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, hFont));
            cell.setBackgroundColor(BRAND_TEAL);
            cell.setPadding(6);
            cell.setBorderColor(BRAND_TEAL);
            table.addCell(cell);
        }
    }

    private void addBodyCell(PdfPTable table, String text, Color bg) {
        PdfPCell cell = new PdfPCell(new Phrase(text, FontFactory.getFont(FontFactory.HELVETICA, 9)));
        cell.setBackgroundColor(bg);
        cell.setPadding(6);
        cell.setBorderColor(new Color(226, 232, 240));
        table.addCell(cell);
    }

    private void addFooter(Document doc, String text) {
        Paragraph footer = new Paragraph(text, FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, SLATE_MUTED));
        footer.setSpacingBefore(18);
        doc.add(footer);
    }
}
