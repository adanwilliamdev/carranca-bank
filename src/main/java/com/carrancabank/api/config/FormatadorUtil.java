package com.carrancabank.api.config;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Component("formatador")
public class FormatadorUtil {
    private static final Locale PT_BR = Locale.of("pt", "BR");

    public String moeda(BigDecimal v) {
        if (v == null) {
            return "R$ 0,00";
        }
        // DecimalFormat não é thread-safe: uma instância por chamada
        return "R$ " + new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(PT_BR)).format(v);
    }
}