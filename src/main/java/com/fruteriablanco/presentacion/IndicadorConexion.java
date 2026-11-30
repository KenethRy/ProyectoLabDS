package com.fruteriablanco.presentacion;

import javax.swing.*;
import java.awt.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class IndicadorConexion extends JLabel {

    private static final Color VERDE = new Color(46, 160, 67);
    private static final Color ROJO = new Color(200, 40, 40);
    private static final int INTERVALO_SEGUNDOS = 5;

    private ScheduledExecutorService planificador;

    public IndicadorConexion() {
        super("● Comprobando...");
        setFont(new Font("SansSerif", Font.PLAIN, 12));
        setForeground(Color.GRAY);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        planificador = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "indicador-conexion");
            t.setDaemon(true);
            return t;
        });
        planificador.scheduleWithFixedDelay(
                () -> actualizar(hayInternet()), 0, INTERVALO_SEGUNDOS, TimeUnit.SECONDS);
    }

    @Override
    public void removeNotify() {
        if (planificador != null) {
            planificador.shutdownNow();
            planificador = null;
        }
        super.removeNotify();
    }

    private void actualizar(boolean conectado) {
        SwingUtilities.invokeLater(() -> {
            setText(conectado ? "● Conectado a internet" : "● Sin conexión a internet");
            setForeground(conectado ? VERDE : ROJO);
        });
    }

    private static boolean hayInternet() {
        String[] servidores = {"1.1.1.1", "8.8.8.8"};
        for (String host : servidores) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, 53), 2000);
                return true;
            } catch (Exception ignorado) {

            }
        }
        return false;
    }
}