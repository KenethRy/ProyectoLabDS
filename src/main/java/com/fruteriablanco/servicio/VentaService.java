
package com.fruteriablanco.servicio;

import com.fruteriablanco.modelo.DetalleVenta;
import com.fruteriablanco.modelo.MetodoPago;
import com.fruteriablanco.modelo.Producto;
import com.fruteriablanco.modelo.Usuario;
import com.fruteriablanco.modelo.Venta;
import com.fruteriablanco.repositorio.ProductoRepository;
import com.fruteriablanco.repositorio.VentaRepository;
import com.fruteriablanco.util.SesionActual;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import com.fruteriablanco.modelo.VentaResumen;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Capa de servicio de VEN-01: reglas para registrar ventas.
 * La pantalla solo llama a estos metodos; aqui viven las validaciones.
 */
public class VentaService {

    private final ProductoRepository productoRepository = new ProductoRepository();
    private final VentaRepository ventaRepository = new VentaRepository();

    /** Productos activos que coinciden con el texto (codigo, nombre o categoria). */
    public List<Producto> buscarProductos(String filtro) throws VentaException {
        try {
            List<Producto> activos = new ArrayList<>();
            for (Producto p : productoRepository.listar(filtro)) {
                if (p.isActivo()) {
                    activos.add(p);
                }
            }
            return activos;
        } catch (SQLException e) {
            throw new VentaException("No se pudo conectar con la base de datos. Verifica que MySQL este encendido.", e);
        }
    }

    /**
     * Agrega un producto al carrito (la venta en proceso).
     * Si el producto ya estaba, suma las cantidades.
     */
    public void agregarProducto(Venta venta, Producto producto, String cantidadTexto) throws VentaException {
        if (producto == null) {
            throw new VentaException("Selecciona un producto.");
        }
        if (!producto.isActivo()) {
            throw new VentaException("El producto esta inactivo.");
        }

        BigDecimal cantidad = leerCantidad(cantidadTexto);

        // Piezas, cajas y bolsas no se venden partidas; el kilo si admite decimales.
        if (producto.getUnidadMedida() != Producto.UnidadMedida.KG
                && cantidad.stripTrailingZeros().scale() > 0) {
            throw new VentaException("Este producto se vende por " + producto.getUnidadMedida()
                    + ": la cantidad debe ser un numero entero.");
        }

        // Cantidad total de este producto en el carrito, contando lo que ya habia
        BigDecimal enCarrito = BigDecimal.ZERO;
        DetalleVenta existente = null;
        for (DetalleVenta d : venta.getDetalles()) {
            if (d.getIdProducto() == producto.getIdProducto()) {
                existente = d;
                enCarrito = d.getCantidad();
            }
        }
        BigDecimal total = enCarrito.add(cantidad);

        if (total.compareTo(producto.getStock()) > 0) {
            throw new VentaException("Stock insuficiente de " + producto.getNombre()
                    + " (disponible: " + producto.getStock() + ").");
        }

        if (existente != null) {
            venta.getDetalles().remove(existente);
        }
        venta.getDetalles().add(new DetalleVenta(
                producto.getIdProducto(), producto.getNombre(), total, producto.getPrecio()));
    }

    /** Quita un renglon del carrito. */
    public void quitarProducto(Venta venta, int idProducto) {
        venta.getDetalles().removeIf(d -> d.getIdProducto() == idProducto);
    }

    /** Confirma la venta: valida y la guarda con su folio, usuario y descuento de inventario. */
    public void confirmar(Venta venta, MetodoPago metodoPago) throws VentaException {
        // Criterio: se rechazan ventas sin productos
        if (venta == null || venta.getDetalles().isEmpty()) {
            throw new VentaException("Agrega al menos un producto a la venta.");
        }
        // Criterio: no existen descuentos duplicados
        if (venta.getIdVenta() != 0) {
            throw new VentaException("Esta venta ya fue registrada.");
        }
        // PAG-01: se debe seleccionar un metodo de pago valido
        if (metodoPago == null) {
            throw new VentaException("Selecciona un metodo de pago.");
        }

        Usuario usuario = SesionActual.getUsuario();
        if (usuario == null) {
            throw new VentaException("No hay una sesion iniciada.");
        }

        venta.setIdUsuario(usuario.getIdUsuario());
        venta.setFolio("V-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")));

        try {
            ventaRepository.guardar(venta, metodoPago);
        } catch (IllegalArgumentException e) {
            // Stock insuficiente o producto inactivo detectado al guardar
            throw new VentaException(e.getMessage(), e);
        } catch (SQLException e) {
            throw new VentaException("No se pudo registrar la venta: " + e.getMessage(), e);
        }
    }

    /**
     * VEN-03: valida el efectivo recibido y calcula el cambio a entregar.
     * Se rechaza vacio, texto, cero, negativo, mas de 2 decimales o menos que el total.
     */
    public BigDecimal calcularCambio(BigDecimal total, String texto) throws VentaException {
        String limpio = texto == null ? "" : texto.trim().replace("$", "").replace(" ", "").replace(',', '.');
        if (limpio.isEmpty()) {
            throw new VentaException("Ingresa el efectivo recibido.");
        }
        BigDecimal recibido;
        try {
            recibido = new BigDecimal(limpio);
        } catch (NumberFormatException e) {
            throw new VentaException("El efectivo recibido debe ser un numero.");
        }
        if (recibido.signum() <= 0) {
            throw new VentaException("El efectivo recibido debe ser mayor a cero.");
        }
        if (recibido.scale() > 2) {
            throw new VentaException("El efectivo recibido admite maximo 2 decimales.");
        }
        if (recibido.compareTo(total) < 0) {
            throw new VentaException(String.format("El efectivo no cubre el total (faltan $%.2f).",
                    total.subtract(recibido)));
        }
        return recibido.subtract(total);
    }

    /**
     * VEN-03: confirma la venta. Si el pago es en efectivo valida lo recibido antes de guardar
     * y devuelve el cambio; con otro metodo de pago devuelve null.
     */
    public BigDecimal confirmar(Venta venta, MetodoPago metodoPago, String efectivoRecibido)
            throws VentaException {
        BigDecimal cambio = null;
        if (metodoPago == MetodoPago.EFECTIVO && venta != null
                && !venta.getDetalles().isEmpty() && venta.getIdVenta() == 0) {
            cambio = calcularCambio(venta.getTotal(), efectivoRecibido);
        }
        confirmar(venta, metodoPago);
        return cambio;
    }

    /** Criterio: se rechazan cantidades invalidas (vacia, texto, cero, negativa, demasiados decimales). */
    private BigDecimal leerCantidad(String texto) throws VentaException {
        String limpio = texto == null ? "" : texto.trim().replace(',', '.');
        if (limpio.isEmpty()) {
            throw new VentaException("Ingresa la cantidad.");
        }

        BigDecimal cantidad;
        try {
            cantidad = new BigDecimal(limpio);
        } catch (NumberFormatException e) {
            throw new VentaException("La cantidad debe ser un numero.");
        }

        if (cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new VentaException("La cantidad debe ser mayor a cero.");
        }
        if (cantidad.stripTrailingZeros().scale() > 3) {
            throw new VentaException("La cantidad admite maximo 3 decimales.");
        }
        return cantidad;
    }
    // ------------------------------------------------------------------
    // ANU-01: anular venta
    // ------------------------------------------------------------------

    private static final int MAX_MOTIVO = 200;

    /**
     * Anula una venta completada (solo Administrador). La venta no se borra: pasa a CANCELADA,
     * el stock regresa al inventario y la anulacion queda en la bitacora con su motivo.
     */
    public void anular(int idVenta, String motivo) throws VentaException {
        Usuario usuario = SesionActual.getUsuario();
        if (usuario == null) {
            throw new VentaException("No hay una sesion iniciada.");
        }
        // Criterio: solo el Administrador puede anular ventas
        if (!usuario.esAdministrador()) {
            throw new VentaException("Solo el Administrador puede anular ventas.");
        }
        // Criterio: el motivo es obligatorio
        String motivoLimpio = motivo == null ? "" : motivo.trim();
        if (motivoLimpio.isEmpty()) {
            throw new VentaException("Ingresa el motivo de la anulacion.");
        }
        if (motivoLimpio.length() > MAX_MOTIVO) {
            throw new VentaException("El motivo permite hasta " + MAX_MOTIVO + " caracteres.");
        }

        try {
            ventaRepository.anular(idVenta, motivoLimpio, usuario.getIdUsuario());
        } catch (IllegalArgumentException e) {
            // Venta inexistente, ya anulada o no completada
            throw new VentaException(e.getMessage(), e);
        } catch (SQLException e) {
            throw new VentaException("No se pudo anular la venta: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------
    // BUS-02: consultar ventas
    // ------------------------------------------------------------------

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    /**
     * Busca ventas por fecha (desde/hasta, formato dd/MM/aaaa), identificador
     * (folio o numero de venta) y producto (nombre o codigo). Todos son opcionales.
     * Si nada coincide devuelve una lista vacia: la pantalla informa que no hay resultados.
     */
    public List<VentaResumen> consultar(String desdeTexto, String hastaTexto,
                                        String identificador, String producto) throws VentaException {
        LocalDate desde = leerFecha(desdeTexto, "desde");
        LocalDate hasta = leerFecha(hastaTexto, "hasta");

        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new VentaException("La fecha \"desde\" no puede ser posterior a la fecha \"hasta\".");
        }

        try {
            return ventaRepository.buscar(desde, hasta, identificador, producto);
        } catch (SQLException e) {
            throw new VentaException("No se pudo consultar las ventas. Verifica que MySQL este encendido.", e);
        }
    }

    /** Productos de una venta ya registrada. */
    public List<DetalleVenta> detalleDe(int idVenta) throws VentaException {
        try {
            return ventaRepository.detalleDe(idVenta);
        } catch (SQLException e) {
            throw new VentaException("No se pudo cargar el detalle de la venta.", e);
        }
    }

    /** Fecha opcional: vacia = sin filtro; si se escribe, debe ser una fecha real dd/MM/aaaa. */
    private LocalDate leerFecha(String texto, String nombreCampo) throws VentaException {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto.trim(), FORMATO_FECHA);
        } catch (DateTimeParseException e) {
            throw new VentaException("La fecha \"" + nombreCampo
                    + "\" no es valida. Usa el formato dd/mm/aaaa (por ejemplo 18/11/2026).");
        }
    }
}
