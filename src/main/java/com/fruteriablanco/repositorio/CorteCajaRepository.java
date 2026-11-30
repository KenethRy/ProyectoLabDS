package com.fruteriablanco.repositorio;

import com.fruteriablanco.modelo.CorteCaja;
import com.fruteriablanco.util.Conexion;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** CAJ-01: consultas de solo lectura para el corte de caja. */
public class CorteCajaRepository {

    /** Totales del periodo [desde, hasta): ventas completadas, anuladas y desglose por metodo de pago. */
    public CorteCaja consultar(String periodo, LocalDateTime desde, LocalDateTime hasta) throws SQLException {
        try (Connection con = Conexion.getConnection()) {
            Object[] completadas = contar(con, "COMPLETADA", desde, hasta);
            Object[] anuladas = contar(con, "CANCELADA", desde, hasta);
            return new CorteCaja(periodo,
                    (Integer) completadas[0], (BigDecimal) completadas[1],
                    (Integer) anuladas[0], (BigDecimal) anuladas[1],
                    porMetodo(con, desde, hasta));
        }
    }

    private Object[] contar(Connection con, String estado, LocalDateTime desde, LocalDateTime hasta)
            throws SQLException {
        String sql = """
                SELECT COUNT(*), COALESCE(SUM(total), 0)
                FROM ventas
                WHERE estado = ? AND fecha_venta >= ? AND fecha_venta < ?
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, estado);
            ps.setTimestamp(2, Timestamp.valueOf(desde));
            ps.setTimestamp(3, Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Object[]{rs.getInt(1), rs.getBigDecimal(2)};
            }
        }
    }

    private List<CorteCaja.Linea> porMetodo(Connection con, LocalDateTime desde, LocalDateTime hasta)
            throws SQLException {
        String sql = """
                SELECT mp.nombre, COUNT(DISTINCT v.id_venta) AS ventas, SUM(p.monto) AS monto
                FROM pagos p
                JOIN ventas v ON v.id_venta = p.id_venta
                JOIN metodos_pago mp ON mp.id_metodo_pago = p.id_metodo_pago
                WHERE v.estado = 'COMPLETADA' AND v.fecha_venta >= ? AND v.fecha_venta < ?
                GROUP BY mp.id_metodo_pago, mp.nombre
                ORDER BY monto DESC
                """;
        List<CorteCaja.Linea> lineas = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lineas.add(new CorteCaja.Linea(rs.getString("nombre"),
                            rs.getInt("ventas"), rs.getBigDecimal("monto")));
                }
            }
        }
        return lineas;
    }
}
