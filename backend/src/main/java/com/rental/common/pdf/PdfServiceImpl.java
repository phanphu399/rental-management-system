package com.rental.common.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;

@Component
public class PdfServiceImpl implements PdfService {

    private final Resource fontRegular;
    private final Resource fontBold;
    private final Resource fontItalic;

    public PdfServiceImpl(Resource pdfFontRegular, Resource pdfFontBold, Resource pdfFontItalic) {
        this.fontRegular = pdfFontRegular;
        this.fontBold = pdfFontBold;
        this.fontItalic = pdfFontItalic;
    }

    @Override
    public byte[] generatePdfFromHtml(String html) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.withHtmlContent(html, "/");

        byte[] regularBytes = fontRegular.getInputStream().readAllBytes();
        byte[] boldBytes = fontBold.getInputStream().readAllBytes();
        byte[] italicBytes = fontItalic.getInputStream().readAllBytes();

        builder.useFont(() -> new ByteArrayInputStream(regularBytes), "Roboto", 400, FontStyle.NORMAL, true);
        builder.useFont(() -> new ByteArrayInputStream(boldBytes), "Roboto", 700, FontStyle.NORMAL, true);
        builder.useFont(() -> new ByteArrayInputStream(italicBytes), "Roboto", 400, FontStyle.ITALIC, true);

        builder.toStream(baos);
        builder.run();
        return baos.toByteArray();
    }

    @Override
    public void streamPdf(byte[] pdfBytes, String filename, HttpServletResponse response) throws Exception {
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        response.setContentLength(pdfBytes.length);
        OutputStream os = response.getOutputStream();
        os.write(pdfBytes);
        os.flush();
    }
}
