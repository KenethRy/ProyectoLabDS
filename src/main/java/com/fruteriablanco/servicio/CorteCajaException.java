package com.fruteriablanco.servicio;

/** Error del corte de caja con un mensaje listo para mostrarse al usuario. */
public class CorteCajaException extends Exception {

    public CorteCajaException(String mensaje) {
        super(mensaje);
    }

    public CorteCajaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
