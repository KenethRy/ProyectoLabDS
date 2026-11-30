package com.fruteriablanco.util;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Campo de fecha con calendario desplegable. Sigue siendo un JTextField (getText/setText),
 * pero no se escribe a mano: al hacer clic se abre un calendario para elegir el dia.
 * Tambien puede elegir solo mes y anio (setModoMes).
 */
public class SelectorFecha extends JTextField {

    private static final Color VERDE = new Color(46, 125, 82);
    private static final Color VERDE_CLARO = new Color(226, 240, 230);
    private static final String[] MESES = {"Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio",
            "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"};
    private static final String[] DIAS = {"D", "L", "M", "M", "J", "V", "S"};

    private DateTimeFormatter formato;
    private boolean modoMes;
    private boolean puedeBorrar = true;
    private Runnable alElegir;

    /** Fecha con formato dd/MM/yyyy. */
    public SelectorFecha(int columnas) {
        this(columnas, "dd/MM/yyyy");
    }

    /** Fecha con el formato indicado, por ejemplo "yyyy-MM-dd". */
    public SelectorFecha(int columnas, String patron) {
        super(columnas);
        this.formato = DateTimeFormatter.ofPattern(patron);
        setEditable(false);
        setBackground(Color.WHITE);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Haz clic para elegir en el calendario");
        setMargin(new Insets(2, 4, 2, 24));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                abrir();
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_F4 || (e.isAltDown() && e.getKeyCode() == KeyEvent.VK_DOWN)) {
                    abrir();
                }
            }
        });
    }

    /** Cambia entre elegir un dia (dd/MM/yyyy) o solo un mes (MM/yyyy). Deja la fecha de hoy. */
    public SelectorFecha setModoMes(boolean mes) {
        this.modoMes = mes;
        this.formato = DateTimeFormatter.ofPattern(mes ? "MM/yyyy" : "dd/MM/yyyy");
        setText(mes ? YearMonth.now().format(formato) : LocalDate.now().format(formato));
        return this;
    }

    /** Para fechas obligatorias: oculta el boton Borrar del calendario. */
    public SelectorFecha obligatoria() {
        this.puedeBorrar = false;
        return this;
    }

    /** Accion que se ejecuta cuando la persona elige una fecha en el calendario. */
    public SelectorFecha alElegir(Runnable accion) {
        this.alElegir = accion;
        return this;
    }

    public void setFecha(LocalDate fecha) {
        setText(fecha == null ? "" : fecha.format(formato));
    }

    // ---------------------- Calendario ----------------------

    private YearMonth mesActual() {
        try {
            String t = getText().trim();
            if (modoMes) {
                return YearMonth.parse(t, formato);
            }
            return YearMonth.from(LocalDate.parse(t, formato));
        } catch (DateTimeParseException e) {
            return YearMonth.now();
        }
    }

    private LocalDate diaElegido() {
        try {
            return modoMes ? null : LocalDate.parse(getText().trim(), formato);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private void abrir() {
        if (!isEnabled()) {
            return;
        }
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(BorderFactory.createLineBorder(VERDE, 1));
        popup.add(modoMes ? panelMeses(popup, mesActual().getYear())
                : panelDias(popup, mesActual()));
        popup.show(this, 0, getHeight());
    }

    private void elegir(JPopupMenu popup, String texto) {
        setText(texto);
        popup.setVisible(false);
        if (alElegir != null) {
            alElegir.run();
        }
    }

    // ----- Vista de dias -----

    private JPanel panelDias(JPopupMenu popup, YearMonth mes) {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        panel.setBackground(Color.WHITE);

        JLabel titulo = new JLabel(MESES[mes.getMonthValue() - 1] + " " + mes.getYear(), SwingConstants.CENTER);
        titulo.setFont(new Font("SansSerif", Font.BOLD, 14));
        titulo.setForeground(VERDE);
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        izquierda.setOpaque(false);
        izquierda.add(navegacion("<<", () -> cambiarPanel(popup, panel, mes.minusYears(1))));
        izquierda.add(navegacion("<", () -> cambiarPanel(popup, panel, mes.minusMonths(1))));
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        derecha.setOpaque(false);
        derecha.add(navegacion(">", () -> cambiarPanel(popup, panel, mes.plusMonths(1))));
        derecha.add(navegacion(">>", () -> cambiarPanel(popup, panel, mes.plusYears(1))));
        cabecera.add(izquierda, BorderLayout.WEST);
        cabecera.add(titulo, BorderLayout.CENTER);
        cabecera.add(derecha, BorderLayout.EAST);

        JPanel rejilla = new JPanel(new GridLayout(7, 7, 2, 2));
        rejilla.setOpaque(false);
        for (String d : DIAS) {
            JLabel l = new JLabel(d, SwingConstants.CENTER);
            l.setFont(new Font("SansSerif", Font.BOLD, 12));
            l.setForeground(new Color(95, 105, 95));
            rejilla.add(l);
        }
        int huecos = mes.atDay(1).getDayOfWeek().getValue() % 7; // domingo = 0
        LocalDate hoy = LocalDate.now();
        LocalDate elegido = diaElegido();
        for (int i = 0; i < 42; i++) {
            int dia = i - huecos + 1;
            if (dia < 1 || dia > mes.lengthOfMonth()) {
                rejilla.add(new JLabel(" "));
                continue;
            }
            LocalDate fecha = mes.atDay(dia);
            JButton b = botonCelda(String.valueOf(dia));
            if (fecha.equals(elegido)) {
                b.setBackground(VERDE);
                b.setForeground(Color.WHITE);
            } else if (fecha.equals(hoy)) {
                b.setBackground(VERDE_CLARO);
                b.setBorder(BorderFactory.createLineBorder(VERDE));
            }
            b.addActionListener(e -> elegir(popup, fecha.format(formato)));
            rejilla.add(b);
        }

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        pie.setOpaque(false);
        JButton btnHoy = navegacion("Hoy", () -> elegir(popup, hoy.format(formato)));
        pie.add(btnHoy);
        if (puedeBorrar) {
            pie.add(navegacion("Borrar", () -> elegir(popup, "")));
        }

        panel.add(cabecera, BorderLayout.NORTH);
        panel.add(rejilla, BorderLayout.CENTER);
        panel.add(pie, BorderLayout.SOUTH);
        panel.setPreferredSize(new Dimension(290, 255));
        return panel;
    }

    // ----- Vista de meses -----

    private JPanel panelMeses(JPopupMenu popup, int anio) {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        panel.setBackground(Color.WHITE);

        JLabel titulo = new JLabel(String.valueOf(anio), SwingConstants.CENTER);
        titulo.setFont(new Font("SansSerif", Font.BOLD, 14));
        titulo.setForeground(VERDE);
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.add(navegacion("<", () -> cambiarPanel(popup, panel, YearMonth.of(anio - 1, 1))), BorderLayout.WEST);
        cabecera.add(titulo, BorderLayout.CENTER);
        cabecera.add(navegacion(">", () -> cambiarPanel(popup, panel, YearMonth.of(anio + 1, 1))), BorderLayout.EAST);

        JPanel rejilla = new JPanel(new GridLayout(4, 3, 4, 4));
        rejilla.setOpaque(false);
        YearMonth ahora = YearMonth.now();
        YearMonth elegido = mesActual();
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = YearMonth.of(anio, m);
            JButton b = botonCelda(MESES[m - 1].substring(0, 3));
            if (ym.equals(elegido)) {
                b.setBackground(VERDE);
                b.setForeground(Color.WHITE);
            } else if (ym.equals(ahora)) {
                b.setBackground(VERDE_CLARO);
            }
            b.addActionListener(e -> elegir(popup, ym.format(formato)));
            rejilla.add(b);
        }

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        pie.setOpaque(false);
        pie.add(navegacion("Este mes", () -> elegir(popup, ahora.format(formato))));
        if (puedeBorrar) {
            pie.add(navegacion("Borrar", () -> elegir(popup, "")));
        }

        panel.add(cabecera, BorderLayout.NORTH);
        panel.add(rejilla, BorderLayout.CENTER);
        panel.add(pie, BorderLayout.SOUTH);
        panel.setPreferredSize(new Dimension(260, 200));
        return panel;
    }

    // ----- Piezas -----

    /** Redibuja el calendario dentro del mismo popup al cambiar de mes o de anio. */
    private void cambiarPanel(JPopupMenu popup, JPanel actual, YearMonth destino) {
        popup.removeAll();
        popup.add(modoMes ? panelMeses(popup, destino.getYear()) : panelDias(popup, destino));
        popup.revalidate();
        popup.repaint();
        popup.pack();
    }

    private JButton botonCelda(String texto) {
        JButton b = new JButton(texto);
        b.setFont(new Font("SansSerif", Font.PLAIN, 12));
        b.setMargin(new Insets(2, 2, 2, 2));
        b.setContentAreaFilled(false);
        b.setOpaque(true);
        b.setBackground(Color.WHITE);
        b.setForeground(new Color(40, 40, 40));
        b.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JButton navegacion(String texto, Runnable accion) {
        JButton b = new JButton(texto);
        b.setFont(new Font("SansSerif", Font.BOLD, 12));
        b.setMargin(new Insets(2, 8, 2, 8));
        b.setContentAreaFilled(false);
        b.setOpaque(true);
        b.setBackground(new Color(236, 240, 237));
        b.setForeground(new Color(40, 70, 55));
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> accion.run());
        return b;
    }

    // ---------------------- Icono de calendario dentro del campo ----------------------

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int x = getWidth() - 20;
        int y = (getHeight() - 13) / 2;
        g2.setColor(VERDE);
        g2.drawRoundRect(x, y, 13, 13, 3, 3);
        g2.fillRect(x, y, 14, 4);
        g2.fillRect(x + 3, y - 2, 2, 3);
        g2.fillRect(x + 9, y - 2, 2, 3);
        g2.fillRect(x + 3, y + 7, 2, 2);
        g2.fillRect(x + 7, y + 7, 2, 2);
        g2.dispose();
    }
}
