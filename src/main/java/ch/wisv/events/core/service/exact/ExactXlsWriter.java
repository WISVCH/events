package ch.wisv.events.core.service.exact;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;

/**
 * Writes an Exact booking as an Excel 97-2003 workbook (.xls), the format the treasurer's Exact import is defined
 * for. Same columns and cell types as the script it replaces: numbers as numbers, the factuurdatum as text.
 */
public final class ExactXlsWriter {

    /** Column headers, in order. */
    public static final List<String> COLUMNS = List.of(
            "Boekjaar",
            "Periode",
            "Omschrijving: kopregel",
            "Factuurdatum",
            "Code betalingsconditie",
            "relatiecode",
            "Grootboekrekening",
            "Omschrijving",
            "Btw-code",
            "Bedrag",
            "Aantal"
    );

    private ExactXlsWriter() {
    }

    /**
     * Write a complete booking.
     *
     * @param booking booking; must be complete
     *
     * @return the .xls file
     *
     * @throws IllegalArgumentException if the booking is not complete
     */
    public static byte[] write(ExactBooking booking) {
        if (!booking.complete()) {
            throw new IllegalArgumentException("The booking is not complete");
        }
        ExactBookingHeader header = booking.header();

        try (HSSFWorkbook workbook = new HSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            Row headerRow = sheet.createRow(0);
            for (int column = 0; column < COLUMNS.size(); column++) {
                headerRow.createCell(column).setCellValue(COLUMNS.get(column));
            }

            int rowIndex = 1;
            for (ExactBookingLine line : booking.lines()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(header.financialYear());
                row.createCell(1).setCellValue(header.period());
                row.createCell(2).setCellValue(header.description());
                row.createCell(3).setCellValue(header.invoiceDate());
                row.createCell(4).setCellValue(header.paymentConditionCode());
                row.createCell(5).setCellValue(header.relationCode());
                row.createCell(6).setCellValue(line.glAccount());
                row.createCell(7).setCellValue(line.description());
                row.createCell(8).setCellValue(line.vatCode().getCode());
                row.createCell(9).setCellValue(line.amount().doubleValue());
                if (line.count() != null) {
                    row.createCell(10).setCellValue(line.count());
                } else {
                    row.createCell(10).setCellValue("");
                }
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
