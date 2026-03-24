package com.multimodal.jhon.document.processor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class PdfProcessor {

    /**
     * Extrae texto de cada página del PDF.
     * Retorna lista de ExtractedPage con número de página y contenido.
     */
    public List<ExtractedPage> extract(byte[] pdfBytes) throws IOException {
        List<ExtractedPage> pages = new ArrayList<>();

        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            int totalPages = doc.getNumberOfPages();

            for (int i = 1; i <= totalPages; i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                String text = stripper.getText(doc).trim();

                if (!text.isBlank()) { // ignorar páginas vacías/solo imágenes
                    pages.add(ExtractedPage.builder()
                            .pageNumber(i)
                            .content(cleanText(text))
                            .build());
                }
            }

            log.info("PDF procesado: {} páginas, {} con texto", totalPages, pages.size());
        }
        return pages;
    }

    // Limpia saltos de línea excesivos y espacios raros del PDF
    private String cleanText(String raw) {
        return raw
                .replaceAll("\r\n|\r", "\n")
                .replaceAll("\n{3,}", "\n\n") // máximo 2 saltos seguidos
                .replaceAll("[ \t]{2,}", " ") // espacios múltiples → uno
                .trim();
    }

    @Data
    @Builder
    public static class ExtractedPage {
        private int pageNumber;
        private String content;
    }
}
