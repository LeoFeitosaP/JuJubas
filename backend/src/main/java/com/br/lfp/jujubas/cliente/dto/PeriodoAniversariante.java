package com.br.lfp.jujubas.cliente.dto;

import com.br.lfp.jujubas.cliente.exception.InvalidAniversariantePeriodoException;

import java.util.Locale;

/**
 * Escopo temporal suportado pela consulta de aniversariantes.
 */
public enum PeriodoAniversariante {
    DIA,
    SEMANA;

    public static PeriodoAniversariante fromParam(String raw) {
        if (raw == null) {
            return DIA;
        }
        String normalizado = raw.trim().toUpperCase(Locale.ROOT);
        if ("DIA".equals(normalizado)) {
            return DIA;
        }
        if ("SEMANA".equals(normalizado)) {
            return SEMANA;
        }
        throw new InvalidAniversariantePeriodoException(
                "Parâmetro 'periodo' inválido. Valores permitidos: DIA, SEMANA.");
    }
}
