package com.gdsemr.dexa.app.ui;

import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;

class DiagnosticReferenceTest {
    @Test
    void bundledReferenceCanBeReadInTheViewer() throws Exception {
        try (InputStream input = getClass().getResourceAsStream("/reference/diagnostic-reference.docx")) {
            assertThat(input).isNotNull();
            String text = DexaMainView.readReferenceText(input.readAllBytes());
            assertThat(text).contains("GDSEMR-DEXA 진단 기준 참고서", "판정 점수 선택", "의사");
        }
    }

    @Test
    void bundledProliaDocumentCanBeReadInTheViewer() throws Exception {
        try (InputStream input = getClass().getResourceAsStream("/reference/prolia.docx")) {
            assertThat(input).isNotNull();
            byte[] document = input.readAllBytes();
            assertThat(DexaMainView.readReferenceText(document)).isNotBlank();
            var xml = DexaMainView.readDocumentXml(document);
            var tables = xml.getElementsByTagNameNS("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "tbl");
            assertThat(tables.getLength()).isEqualTo(2);
            var firstTable = (org.w3c.dom.Element) tables.item(0);
            assertThat(firstTable.getElementsByTagNameNS("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "tr").getLength()).isEqualTo(5);
        }
    }
}
