package com.rental.common.pdf;

import jakarta.servlet.http.HttpServletResponse;

public interface PdfService {

    byte[] generatePdfFromHtml(String html) throws Exception;

    void streamPdf(byte[] pdfBytes, String filename, HttpServletResponse response) throws Exception;
}
