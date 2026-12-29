
package com.smarthrms.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;

@Service
public class ResumeTextExtractionService {

    public String extractText(Resource resource) {

        try (InputStream input = resource.getInputStream();
             PDDocument document =
                     Loader.loadPDF(input.readAllBytes())) {

            PDFTextStripper stripper = new PDFTextStripper();

            String text = stripper.getText(document).trim();

            if (text.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "No readable text found in resume"
                );
            }

            if (text.length() > 20000) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Resume text exceeds analysis limit"
                );
            }

            return text;

        } catch (IOException e) {

            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Unable to extract resume text"
            );
        }
    }
}

