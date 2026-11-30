package com.fruteriablanco.modelo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Datos ya armados de una venta para imprimir o guardar como comprobante. */
public record Comprobante(
        String folio,
        LocalDateTime fecha,
        String cajero,
        List<Linea> lineas,
        List<Pago> pagos,
        BigDecimal subtotal,
        BigDecimal total,
        BigDecimal efectivoRecibido,
        BigDecimal cambio) {

    /** Comprobante sin datos de efectivo (pagos con tarjeta o transferencia). */
    public Comprobante(String folio, LocalDateTime fecha, String cajero, List<Linea> lineas,
                       List<Pago> pagos, BigDecimal subtotal, BigDecimal total) {
        this(folio, fecha, cajero, lineas, pagos, subtotal, total, null, null);
    }

    /** VEN-03: copia del comprobante con el efectivo recibido y el cambio entregado. */
    public Comprobante conEfectivo(BigDecimal recibido, BigDecimal cambio) {
        return new Comprobante(folio, fecha, cajero, lineas, pagos, subtotal, total, recibido, cambio);
    }

    public record Linea(String nombre, String unidad, BigDecimal cantidad,
                        BigDecimal precioUnitario, BigDecimal subtotal) {
    }

    public record Pago(String metodo, BigDecimal monto, String referencia) {
    }
}