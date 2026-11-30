package com.fruteriablanco.servicio;

import com.fruteriablanco.modelo.CorteCaja;
import com.fruteriablanco.modelo.Usuario;
import com.fruteriablanco.repositorio.CorteCajaRepository;
import com.fruteriablanco.util.SesionActual;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/** CAJ-01: reglas del corte de caja diario y mensual (solo Administrador). */
public class CorteCajaService {

    private static final DateTimeFormatter DIA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter MES =
            DateTimeFormatter.ofPattern("MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final CorteCajaRepository repositorio = new CorteCajaRepository();

    /** Corte de un dia. El texto debe ser dd/mm/aaaa. */
    public CorteCaja diario(String texto) throws CorteCajaException {
        exigirAdministrador();
        LocalDate dia;
        try {
            dia = LocalDate.parse(texto == null ? "" : texto.trim(), DIA);
        } catch (DateTimeParseException e) {
            throw new CorteCajaException("Escribe la fecha como dd/mm/aaaa (por ejemplo 27/11/2026).");
        }
        return consultar("Dia " + dia.format(DIA), dia, dia.plusDays(1));
    }

    /** Corte de un mes. El texto debe ser mm/aaaa. */
    public CorteCaja mensual(String texto) throws CorteCajaException {
        exigirAdministrador();
        YearMonth mes;
        try {
            mes = YearMonth.parse(texto == null ? "" : texto.trim(), MES);
        } catch (DateTimeParseException e) {
            throw new CorteCajaException("Escribe el mes como mm/aaaa (por ejemplo 11/2026).");
        }
        return consultar("Mes " + mes.format(MES), mes.atDay(1), mes.plusMonths(1).atDay(1));
    }

    private CorteCaja consultar(String periodo, LocalDate desde, LocalDate hasta) throws CorteCajaException {
        try {
            return repositorio.consultar(periodo, desde.atStartOfDay(), hasta.atStartOfDay());
        } catch (SQLException e) {
            throw new CorteCajaException("No se pudo generar el corte de caja: " + e.getMessage(), e);
        }
    }

    private void exigirAdministrador() throws CorteCajaException {
        Usuario u = SesionActual.getUsuario();
        if (u == null || !u.esAdministrador()) {
            throw new CorteCajaException("Solo el rol Administrador puede consultar el corte de caja.");
        }
    }
}
