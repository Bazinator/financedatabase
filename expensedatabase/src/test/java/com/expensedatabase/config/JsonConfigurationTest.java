package com.expensedatabase.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class JsonConfigurationTest {
    @Test
    void writesDatesAsIsoStringsForCliOutput() throws Exception {
        String json = new JsonConfiguration().objectMapper().writeValueAsString(LocalDate.of(2026, 6, 1));

        assertThat(json).isEqualTo("\"2026-06-01\"");
    }
}
