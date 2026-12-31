package com.acme.workreport.unit;

import com.acme.workreport.whatsapp.RetryPolicy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RetryPolicyTest {

    @Test
    void backoffDoublesAndIsCapped() {
        assertThat(RetryPolicy.backoffSeconds(1, 60, 1800)).isEqualTo(60);
        assertThat(RetryPolicy.backoffSeconds(2, 60, 1800)).isEqualTo(120);
        assertThat(RetryPolicy.backoffSeconds(3, 60, 1800)).isEqualTo(240);
        assertThat(RetryPolicy.backoffSeconds(6, 60, 1800)).isEqualTo(1800);
        assertThat(RetryPolicy.backoffSeconds(500, 60, 1800)).isEqualTo(1800);
    }
}
