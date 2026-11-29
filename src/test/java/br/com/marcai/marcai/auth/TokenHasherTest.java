package br.com.marcai.marcai.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class TokenHasherTest {

    @Test
    void tokensSaoDiferentesEOHashTem64Caracteres() {
        String a = TokenHasher.newToken();
        String b = TokenHasher.newToken();
        assertNotEquals(a, b);
        assertEquals(64, TokenHasher.sha256(a).length());
    }

    @Test
    void mesmoTextoGeraMesmoHash() {
        assertEquals(TokenHasher.sha256("abc"), TokenHasher.sha256("abc"));
    }
}
