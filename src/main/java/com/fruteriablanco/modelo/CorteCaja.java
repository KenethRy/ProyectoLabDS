package com.fruteriablanco.modelo;

import java.math.BigDecimal;
import java.util.List;

/** CAJ-01: resultado de un corte de caja (diario o mensual). */
public record CorteCaja(String periodo, int ventas, BigDecimal total,
                        int anuladas, BigDecimal totalAnuladas, List<Linea> porMetodo) {

    /** Total cobrado con un metodo de pago. */
    public record Linea(String metodo, int ventas, BigDecimal monto) {
    }
}
