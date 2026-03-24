package com.multimodal.jhon.document.processor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class ExcelProcessor {

    public List<ExtractedSheet> extract(byte[] excelBytes) throws IOException {
        List<ExtractedSheet> sheets = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(
                new ByteArrayInputStream(excelBytes))) {

            for (Sheet sheet : workbook) {
                String content = convertSheetToText(sheet);
                if (!content.isBlank()) {
                    sheets.add(ExtractedSheet.builder()
                            .sheetName(sheet.getSheetName())
                            .content(content)
                            .rowCount(sheet.getLastRowNum())
                            .build());
                }
            }
        }
        return sheets;
    }

    private String convertSheetToText(Sheet sheet) {
        StringBuilder sb = new StringBuilder();
        DataFormatter fmt = new DataFormatter();

        // Primer fila = headers
        Row headerRow = sheet.getRow(0);
        if (headerRow == null)
            return "";

        List<String> headers = new ArrayList<>();
        for (Cell cell : headerRow) {
            headers.add(fmt.formatCellValue(cell));
        }

        sb.append("Hoja: ").append(sheet.getSheetName()).append("\n");
        sb.append("Columnas: ").append(String.join(", ", headers)).append("\n\n");

        // Resto de filas → formato "Header: valor, Header: valor"
        for (int rowIdx = 1; rowIdx <= sheet.getLastRowNum(); rowIdx++) {
            Row row = sheet.getRow(rowIdx);
            if (row == null)
                continue;

            List<String> cells = new ArrayList<>();
            for (int colIdx = 0; colIdx < headers.size(); colIdx++) {
                Cell cell = row.getCell(colIdx);
                String val = cell != null ? fmt.formatCellValue(cell).trim() : "";
                if (!val.isEmpty()) {
                    // Evitar excepciones si hay datos sin encabezados
                    String headerName = colIdx < headers.size() ? headers.get(colIdx) : "Col_" + (colIdx + 1);
                    cells.add(headerName + ": " + val);
                }
            }
            if (!cells.isEmpty()) {
                sb.append("Fila ").append(rowIdx).append(": ")
                        .append(String.join(" | ", cells)).append("\n");
            }
        }
        return sb.toString();
    }

    @Data
    @Builder
    public static class ExtractedSheet {
        private String sheetName;
        private String content;
        private int rowCount;
    }

}
