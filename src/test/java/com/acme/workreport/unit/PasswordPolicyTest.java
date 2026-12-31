package com.acme.workreport.unit;

import com.acme.workreport.security.PasswordPolicy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordPolicyTest {

    @Test
    void acceptsLongPasswordsWithLetterAndDigit() {
        assertThat(PasswordPolicy.isAcceptable("Welcome12345")).isTrue();
    }

    @Test
    void rejectsShortOrSingleClassPasswords() {
        assertThat(PasswordPolicy.isAcceptable("Short1")).isFalse();
        assertThat(PasswordPolicy.isAcceptable("onlyletterslong")).isFalse();
        assertThat(PasswordPolicy.isAcceptable("12345678901234")).isFalse();
        assertThat(PasswordPolicy.isAcceptable(null)).isFalse();
    }

    @Test
    void generatedTemporaryPasswordsAreStrongAndUnique() {
        String a = PasswordPolicy.generateTemporary();
        String b = PasswordPolicy.generateTemporary();
        assertThat(a).hasSize(14).isNotEqualTo(b);
        assertThat(PasswordPolicy.isAcceptable(a)).isTrue();
    }
}
