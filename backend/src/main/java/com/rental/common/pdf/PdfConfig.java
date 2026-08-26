package com.rental.common.pdf;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

@Configuration
public class PdfConfig {

    @Bean
    public TemplateEngine pdfTemplateEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/pdf/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode("HTML");
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false);
        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    @Bean
    public Resource pdfFontRegular() {
        return new ClassPathResource("fonts/Roboto-Regular.ttf");
    }

    @Bean
    public Resource pdfFontBold() {
        return new ClassPathResource("fonts/Roboto-Bold.ttf");
    }

    @Bean
    public Resource pdfFontItalic() {
        return new ClassPathResource("fonts/Roboto-Italic.ttf");
    }
}
