package com.gdsemr.dexa.core.contract;

import com.gdsemr.dexa.core.model.DxaScanData;

import java.io.File;
import java.io.InputStream;

/**
 * Contract for parsing DEXA reports from PDF files, streams, or images.
 */
public interface DxaParsingContract {

    /**
     * Parses a DEXA report file (e.g. GE Lunar DPX yay.pdf).
     */
    DxaScanData parse(File file) throws Exception;

    /**
     * Parses a DEXA report from input stream.
     */
    DxaScanData parse(InputStream inputStream, String fileName) throws Exception;

    /**
     * Checks if this parser supports the given format or equipment.
     */
    boolean supports(String mimeTypeOrExtension);
}
