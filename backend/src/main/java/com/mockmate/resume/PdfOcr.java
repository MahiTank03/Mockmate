package com.mockmate.resume;

import org.apache.pdfbox.pdmodel.PDDocument;

/** Reads the text on the pages of a scanned PDF. */
public interface PdfOcr {

    /** True when the reading program is installed and works. */
    boolean isAvailable();

    /** The text on every page, or an empty string when nothing could be read. */
    String read(PDDocument document);
}