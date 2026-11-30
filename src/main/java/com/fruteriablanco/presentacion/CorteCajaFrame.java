package com.fruteriablanco.presentacion;

import com.fruteriablanco.modelo.CorteCaja;
import com.fruteriablanco.modelo.MetodoPago;
import com.fruteriablanco.modelo.Usuario;
import com.fruteriablanco.servicio.CorteCajaException;
import com.fruteriablanco.servicio.CorteCajaService;
import com.fruteriablanco.util.Navegacion;
import com.fruteriablanco.util.SelectorFecha;
import com.fruteriablanco.util.SesionActual;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Pantalla del corte de caja diario y mensual (CAJ-01). Solo Administrador. */
public class CorteCajaFrame extends JFrame {

    private static final Color VERDE = new Color(46, 125, 82);
    private static final Color FONDO = new Color(247, 250, 246);
    private static final Color ROJO = new Color(180, 30, 30);
    private static final Color GRIS = new Color(85, 95, 85);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Logger LOG = Logger.getLogger(CorteCajaFrame.class.getName());

    private final CorteCajaService servicio = new CorteCajaService();

    private final JComboBox<String> cboTipo = new JComboBox<>(new String[]{"Diario", "Mensual"});
    private final SelectorFecha txtPeriodo = new SelectorFecha(9).obligatoria();
    private final JLabel lblFormato = new JLabel("(clic para elegir)");

    private final JLabel lblPeriodo = new JLabel(" ");
    private final JLabel lblVentas = new JLabel(" ");
    private final JLabel lblTotal = new JLabel(" ");
    private final JLabel lblAnuladas = new JLabel(" ");
    private final JLabel lblMensaje = new JLabel(" ");

    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Método de pago", "Ventas", "Monto cobrado"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);

    public CorteCajaFrame() {
        super("Corte de caja - Frutería Blanco");

        Usuario usuario = SesionActual.getUsuario();
        if (usuario == null || !usuario.esAdministrador()) {
            JOptionPane.showMessageDialog(null,
                    "Solo el rol Administrador puede consultar el corte de caja.",
                    "Acceso restringido", JOptionPane.WARNING_MESSAGE);
            dispose();
            return;
        }

        construirInterfaz();
        txtPeriodo.setText(LocalDate.now().format(DIA));
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(700, 520);
        setLocationRelativeTo(null);
        generar();
    }

    private void construirInterfaz() {
        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // ---------- Filtros ----------
        lblFormato.setForeground(GRIS);
        JButton btnGenerar = new JButton("Generar corte");
        estilizar(btnGenerar, VERDE, Color.WHITE);
        btnGenerar.addActionListener(e -> generar());
        txtPeriodo.alElegir(this::generar);
        cboTipo.addActionListener(e -> cambiarTipo());

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filtros.setOpaque(false);
        filtros.add(etiqueta("Tipo de corte:"));
        filtros.add(cboTipo);
        filtros.add(etiqueta("Periodo:"));
        filtros.add(txtPeriodo);
        filtros.add(lblFormato);
        filtros.add(btnGenerar);
        filtros.add(Navegacion.botonVolver(this));

        // ---------- Resumen ----------
        lblPeriodo.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblPeriodo.setForeground(new Color(30, 90, 58));
        lblVentas.setFont(new Font("SansSerif", Font.PLAIN, 15));
        lblTotal.setFont(new Font("SansSerif", Font.BOLD, 24));
        lblTotal.setForeground(VERDE);
        lblAnuladas.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lblAnuladas.setForeground(GRIS);

        JPanel resumen = new JPanel(new GridLayout(4, 1, 0, 2));
        resumen.setOpaque(false);
        resumen.add(lblPeriodo);
        resumen.add(lblVentas);
        resumen.add(lblTotal);
        resumen.add(lblAnuladas);

        tabla.setRowHeight(26);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createTitledBorder("Desglose por método de pago"));
        scroll.setOpaque(false);

        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.setOpaque(false);
        centro.add(resumen, BorderLayout.NORTH);
        centro.add(scroll, BorderLayout.CENTER);

        lblMensaje.setFont(new Font("SansSerif", Font.PLAIN, 13));

        raiz.add(filtros, BorderLayout.NORTH);
        raiz.add(centro, BorderLayout.CENTER);
        raiz.add(lblMensaje, BorderLayout.SOUTH);
        setContentPane(raiz);
    }

    // ---------------------- Acciones ----------------------

    private void cambiarTipo() {
        if ("Diario".equals(cboTipo.getSelectedItem())) {
            txtPeriodo.setModoMes(false);
        } else {
            txtPeriodo.setModoMes(true);
        }
        generar();
    }

    private void generar() {
        // 1. Validar sesion (defensa extra: la sesion pudo cerrarse)
        Usuario usuario = SesionActual.getUsuario();
        if (usuario == null || !usuario.esAdministrador()) {
            limpiarResultado();
            mensaje("Sesión no válida o sin permisos para consultar el corte.", ROJO);
            return;
        }

        // 2. Validar entrada
        String periodo = txtPeriodo.getText() == null ? "" : txtPeriodo.getText().trim();
        if (periodo.isEmpty()) {
            limpiarResultado();
            mensaje("Seleccione un periodo válido.", ROJO);
            return;
        }

        boolean diario = "Diario".equals(cboTipo.getSelectedItem());
        lblFormato.setText(diario ? "(día)" : "(mes)");

        try {
            CorteCaja corte = diario ? servicio.diario(periodo) : servicio.mensual(periodo);
            mostrar(corte);
        } catch (CorteCajaException e) {
            // Error de negocio esperado (periodo invalido, etc.)
            limpiarResultado();
            mensaje(e.getMessage(), ROJO);
        } catch (RuntimeException e) {
            // Error inesperado (BD, null, etc.): mensaje corto al usuario, detalle al registro
            LOG.log(Level.SEVERE, "Error al generar el corte de caja", e);
            limpiarResultado();
            mensaje("No se pudo generar el corte. Inténtelo de nuevo o avise al administrador del sistema.", ROJO);
        }
    }

    private void mostrar(CorteCaja corte) {
        if (corte == null) {
            limpiarResultado();
            mensaje("No se obtuvo información del corte.", ROJO);
            return;
        }

        lblPeriodo.setText("Corte de caja - " + corte.periodo());
        lblVentas.setText("Ventas completadas: " + corte.ventas());
        lblTotal.setText("Total vendido: " + dinero(corte.total()));
        lblAnuladas.setText(corte.anuladas() == 0
                ? "Sin ventas anuladas en el periodo."
                : "Ventas anuladas: " + corte.anuladas() + " por " + dinero(corte.totalAnuladas())
                + " (no se incluyen en el total).");

        // Siempre se listan los tres métodos, aunque no tengan ventas
        Map<String, CorteCaja.Linea> porNombre = new HashMap<>();
        for (CorteCaja.Linea l : corte.porMetodo()) {
            porNombre.put(l.metodo(), l);
        }
        modelo.setRowCount(0);
        for (MetodoPago m : MetodoPago.values()) {
            CorteCaja.Linea l = porNombre.get(m.getNombre());
            modelo.addRow(new Object[]{m.getNombre(),
                    l == null ? 0 : l.ventas(),
                    dinero(l == null ? BigDecimal.ZERO : l.monto())});
        }
        modelo.addRow(new Object[]{"TOTAL", corte.ventas(), dinero(corte.total())});

        if (corte.ventas() == 0) {
            mensaje("No hubo ventas completadas en ese periodo.", GRIS);
        } else {
            mensaje(" ", GRIS);
        }
    }

    // ---------------------- Utilidades ----------------------

    /** Limpia los resultados mostrados para evitar datos "pegados" de una consulta previa. */
    private void limpiarResultado() {
        lblPeriodo.setText(" ");
        lblVentas.setText(" ");
        lblTotal.setText(" ");
        lblAnuladas.setText(" ");
        modelo.setRowCount(0);
    }

    private void mensaje(String texto, Color color) {
        lblMensaje.setForeground(color);
        lblMensaje.setText(texto);
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(new Font("SansSerif", Font.BOLD, 13));
        return l;
    }

    private String dinero(BigDecimal valor) {
        return String.format("$%.2f", valor);
    }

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