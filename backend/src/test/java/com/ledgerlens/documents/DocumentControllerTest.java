package com.ledgerlens.documents;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DocumentControllerTest {

    @Test
    void sanitizesFilenames() {
        assertThat(DocumentController.sanitize("../../etc/passwd")).isEqualTo("passwd.pdf");
        assertThat(DocumentController.sanitize("C:\\docs\\KYC Policy (v2).pdf")).isEqualTo("KYC_Policy__v2_.pdf");
        assertThat(DocumentController.sanitize(null)).isEqualTo("policy.pdf");
        assertThat(DocumentController.sanitize(".hidden.pdf")).isEqualTo("policy.hidden.pdf");
    }
}
