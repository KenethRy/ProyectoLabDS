
package com.fruteriablanco.presentacion;

import com.fruteriablanco.modelo.DetalleVenta;
import com.fruteriablanco.modelo.MetodoPago;
import com.fruteriablanco.modelo.Producto;
import com.fruteriablanco.modelo.Venta;
import com.fruteriablanco.servicio.VentaException;
import com.fruteriablanco.servicio.VentaService;

import com.fruteriablanco.util.Navegacion;

import javax.swing.*;
        import javax.swing.table.DefaultTableModel;
import java.awt.*;
        import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Pantalla para registrar ventas (VEN-01). */
public class VentaFrame extends JFrame {

    private static final Color VERDE = new Color(46, 125, 82);
    private static final Color FONDO = new Color(247, 250, 246);

    private final VentaService servicio = new VentaService();
    private Venta venta = new Venta();
    private List<Producto> productosMostrados = new ArrayList<>();

    private final JTextField txtBuscar = new JTextField(18);
    private final JTextField txtCantidad = new JTextField(6);
    private final JComboBox<MetodoPago> cboMetodoPago = new JComboBox<>(MetodoPago.values());

    private final DefaultTableModel modeloProductos = new DefaultTableModel(
            new String[]{"Código", "Producto", "Unidad", "Precio", "Stock"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablaProductos = new JTable(modeloProductos);

    private final DefaultTableModel modeloCarrito = new DefaultTableModel(
            new String[]{"Producto", "Cantidad", "Precio", "Subtotal"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablaCarrito = new JTable(modeloCarrito);

    private final JLabel lblSubtotal = new JLabel("Subtotal: $0.00");
    private final JLabel lblTotal = new JLabel("Total: $0.00");
    private final JLabel lblMensaje = new JLabel(" ");

    // VEN-03: efectivo recibido y cambio
    private final JTextField txtRecibido = new JTextField(8);
    private final JLabel lblCambio = new JLabel(" ");
    private final JPanel panelEfectivo = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));

    public VentaFrame() {
        super("Registrar venta - Frutería Blanco");
        construirInterfaz();
        cargarProductos();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(840, 690);
        setLocationRelativeTo(null);
    }

    private void construirInterfaz() {
        JPanel raiz = new JPanel(new BorderLayout(0, 10));
        raiz.setBackground(FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // ---------- Parte de arriba: busqueda de productos ----------
        JPanel panelBuscar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        panelBuscar.setOpaque(false);
        JLabel lblBuscar = new JLabel("Buscar producto:");
        lblBuscar.setFont(new Font("SansSerif", Font.BOLD, 13));
        JButton btnBuscar = new JButton("Buscar");
        estilizar(btnBuscar, VERDE, Color.WHITE);
        btnBuscar.addActionListener(e -> cargarProductos());
        txtBuscar.addActionListener(e -> cargarProductos()); // Enter busca
        panelBuscar.add(lblBuscar);
        panelBuscar.add(txtBuscar);
        panelBuscar.add(btnBuscar);

        // ---------- Tabla de productos + cantidad ----------
        tablaProductos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablaProductos.setRowHeight(24);
        JScrollPane scrollProductos = new JScrollPane(tablaProductos);
        scrollProductos.setBorder(BorderFactory.createTitledBorder("Productos disponibles"));
        scrollProductos.setOpaque(false);

        JPanel panelAgregar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        panelAgregar.setOpaque(false);
        JLabel lblCantidad = new JLabel("Cantidad o KG:");
        lblCantidad.setFont(new Font("SansSerif", Font.BOLD, 13));
        JButton btnAgregar = new JButton("Agregar a la venta");
        estilizar(btnAgregar, VERDE, Color.WHITE);
        btnAgregar.addActionListener(e -> agregar());
        txtCantidad.addActionListener(e -> agregar()); // Enter agrega
        panelAgregar.add(lblCantidad);
        panelAgregar.add(txtCantidad);
        panelAgregar.add(btnAgregar);

        JPanel panelProductos = new JPanel(new BorderLayout());
        panelProductos.setOpaque(false);
        panelProductos.add(scrollProductos, BorderLayout.CENTER);
        panelProductos.add(panelAgregar, BorderLayout.SOUTH);

        // ---------- Tabla del carrito ----------
        tablaCarrito.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablaCarrito.setRowHeight(24);
        JScrollPane scrollCarrito = new JScrollPane(tablaCarrito);
        scrollCarrito.setBorder(BorderFactory.createTitledBorder("Venta actual"));
        scrollCarrito.setOpaque(false);

        JPanel centro = new JPanel(new GridLayout(2, 1, 0, 10));
        centro.setOpaque(false);
        centro.add(panelProductos);
        centro.add(scrollCarrito);

        // ---------- Parte de abajo: totales y botones ----------
        lblSubtotal.setFont(new Font("SansSerif", Font.PLAIN, 14));
        lblTotal.setFont(new Font("SansSerif", Font.BOLD, 20));
        lblTotal.setForeground(VERDE);
        lblMensaje.setForeground(new Color(180, 30, 30));

        // Sin metodo preseleccionado: el empleado debe elegirlo (PAG-01)
        cboMetodoPago.setSelectedIndex(-1);
        JPanel panelPago = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        panelPago.setOpaque(false);
        panelPago.add(new JLabel("Método de pago:"));
        panelPago.add(cboMetodoPago);

        // VEN-03: solo con pago en efectivo se pide cuanto entrega el cliente y se muestra el cambio
        JLabel lblRecibido = new JLabel("Efectivo recibido: $");
        lblRecibido.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblCambio.setFont(new Font("SansSerif", Font.BOLD, 15));
        panelEfectivo.setOpaque(false);
        panelEfectivo.add(lblRecibido);
        panelEfectivo.add(txtRecibido);
        panelEfectivo.add(lblCambio);
        panelEfectivo.setVisible(false);
        cboMetodoPago.addActionListener(e -> alternarEfectivo());
        txtRecibido.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                actualizarCambio();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                actualizarCambio();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                actualizarCambio();
            }
        });
        txtRecibido.addActionListener(e -> confirmar()); // Enter confirma

        JPanel totales = new JPanel(new GridLayout(5, 1));
        totales.setOpaque(false);
        totales.add(lblSubtotal);
        totales.add(lblTotal);
        totales.add(panelPago);
        totales.add(panelEfectivo);
        totales.add(lblMensaje);

        JButton btnQuitar = new JButton("Quitar producto");
        estilizar(btnQuitar, new Color(230, 230, 230), new Color(60, 60, 60));
        btnQuitar.addActionListener(e -> quitar());

        JButton btnConfirmar = new JButton("Confirmar venta");
        estilizar(btnConfirmar, VERDE, Color.WHITE);
        btnConfirmar.setFont(new Font("SansSerif", Font.BOLD, 15));
        btnConfirmar.addActionListener(e -> confirmar());

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botones.setOpaque(false);
        botones.add(Navegacion.botonVolver(this, this::confirmarSalida));
        botones.add(btnQuitar);
        botones.add(btnConfirmar);

        JPanel abajo = new JPanel(new BorderLayout());
        abajo.setOpaque(false);
        abajo.add(totales, BorderLayout.WEST);
        abajo.add(botones, BorderLayout.EAST);

        raiz.add(panelBuscar, BorderLayout.NORTH);
        raiz.add(centro, BorderLayout.CENTER);
        raiz.add(abajo, BorderLayout.SOUTH);
        setContentPane(raiz);
    }

    // ---------------------- Acciones ----------------------

    private void cargarProductos() {
        try {
            productosMostrados = servicio.buscarProductos(txtBuscar.getText());
            modeloProductos.setRowCount(0);
            for (Producto p : productosMostrados) {
                modeloProductos.addRow(new Object[]{
                        p.getCodigo(), p.getNombre(), p.getUnidadMedida(),
                        dinero(p.getPrecio()), p.getStock().stripTrailingZeros().toPlainString()
                });
            }
            lblMensaje.setText(" ");
        } catch (VentaException e) {
            mostrarError(e.getMessage());
        }
    }

    private void agregar() {
        int fila = tablaProductos.getSelectedRow();
        Producto producto = fila >= 0 ? productosMostrados.get(fila) : null;
        try {
            servicio.agregarProducto(venta, producto, txtCantidad.getText());
            txtCantidad.setText("");
            lblMensaje.setText(" ");
            refrescarCarrito();
        } catch (VentaException e) {
            mostrarError(e.getMessage());
        }
    }

    private void quitar() {
        int fila = tablaCarrito.getSelectedRow();
        if (fila < 0) {
            mostrarError("Selecciona un producto de la venta para quitarlo.");
            return;
        }
        servicio.quitarProducto(venta, venta.getDetalles().get(fila).getIdProducto());
        lblMensaje.setText(" ");
        refrescarCarrito();
    }

    private void confirmar() {
        try {
            MetodoPago metodo = (MetodoPago) cboMetodoPago.getSelectedItem();
            // VEN-03: con efectivo se valida lo recibido y se obtiene el cambio
            BigDecimal totalVenta = venta.getTotal();
            BigDecimal cambio = servicio.confirmar(venta, metodo, txtRecibido.getText());
            BigDecimal recibido = cambio == null ? null : totalVenta.add(cambio);

            int idVenta = venta.getIdVenta();

            venta = new Venta();
            cboMetodoPago.setSelectedIndex(-1);
            txtRecibido.setText("");
            refrescarCarrito();
            cargarProductos();

            if (cambio != null) {
                JOptionPane.showMessageDialog(this,
                        "Cambio a entregar: " + dinero(cambio),
                        "Venta registrada", JOptionPane.INFORMATION_MESSAGE);
            }
            ComprobanteDialog.emitir(this, idVenta, recibido, cambio);
        } catch (VentaException e) {
            mostrarError(e.getMessage());
        }
    }

    /** Si hay productos sin confirmar, pregunta antes de volver al menu. */
    private boolean confirmarSalida() {
        if (venta.getDetalles().isEmpty()) {
            return true;
        }
        return JOptionPane.showConfirmDialog(this,
                "La venta actual no se ha confirmado y se perdera. Volver al menu?",
                "Venta sin confirmar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void refrescarCarrito() {
        modeloCarrito.setRowCount(0);
        for (DetalleVenta d : venta.getDetalles()) {
            modeloCarrito.addRow(new Object[]{
                    d.getNombreProducto(),
                    d.getCantidad().stripTrailingZeros().toPlainString(),
                    dinero(d.getPrecioUnitario()),
                    dinero(d.getSubtotal())
            });
        }
        lblSubtotal.setText("Subtotal: " + dinero(venta.getSubtotal()));
        lblTotal.setText("Total: " + dinero(venta.getTotal()));
        actualizarCambio();
    }

    // ---------------------- VEN-03: efectivo y cambio ----------------------

    private boolean pagaConEfectivo() {
        return cboMetodoPago.getSelectedItem() == MetodoPago.EFECTIVO;
    }

    private void alternarEfectivo() {
        boolean efectivo = pagaConEfectivo();
        panelEfectivo.setVisible(efectivo);
        if (!efectivo) {
            txtRecibido.setText("");
        }
        actualizarCambio();
        if (efectivo) {
            txtRecibido.requestFocusInWindow();
        }
    }

    /** Recalcula el cambio en vivo mientras se escribe el efectivo recibido. */
    private void actualizarCambio() {
        if (!pagaConEfectivo()) {
            lblCambio.setText(" ");
            return;
        }
        if (txtRecibido.getText().trim().isEmpty()) {
            lblCambio.setForeground(new Color(85, 95, 85));
            lblCambio.setText("Cambio: --");
            return;
        }
        try {
            BigDecimal cambio = servicio.calcularCambio(venta.getTotal(), txtRecibido.getText());
            lblCambio.setForeground(VERDE);
            lblCambio.setText("Cambio: " + dinero(cambio));
        } catch (VentaException e) {
            lblCambio.setForeground(new Color(180, 30, 30));
            lblCambio.setText(e.getMessage());
        }
    }

    // ---------------------- Utilidades ----------------------

    private void mostrarError(String mensaje) {
        lblMensaje.setText(mensaje);
    }

    private String dinero(BigDecimal valor) {
        return String.format("$%.2f", valor);
    }

    /** Mismo estilo de botones que el resto de la aplicacion. */
    private void estilizar(JButton boton, Color fondo, Color letra) {
        boton.setContentAreaFilled(false);
        boton.setOpaque(true);
        boton.setBorderPainted(false);
        boton.setBackground(fondo);
        boton.setForeground(letra);
        boton.setFont(new Font("SansSerif", Font.BOLD, 13));
        boton.setFocusPainted(false);
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boton.setMargin(new Insets(6, 14, 6, 14));
    }
}
