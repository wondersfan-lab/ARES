package com.uniajc.modelo;

import com.uniajc.servicios.GuiaService;

public class Transportadora {

    public static final String SERVICIO_ENVIO = "ENVIO";
    public static final String SERVICIO_RECEPCION = "RECEPCION";
    public static final String SERVICIO_AMBOS = "AMBOS";

    private int id;
    private String nombre;
    private String nit;
    private String telefonoContacto;
    private String direccion;
    private String tipoServicio = SERVICIO_AMBOS;
    private String prefijoGuia;
    private boolean activo = true;

    public Transportadora() {}

    public Transportadora(int id, String nombre, String nit, String telefonoContacto,
                          String direccion, String tipoServicio, boolean activo) {
        this(id, nombre, nit, telefonoContacto, direccion, tipoServicio,
                GuiaService.derivarPrefijoPorDefecto(nombre), activo);
    }

    public Transportadora(int id, String nombre, String nit, String telefonoContacto,
                          String direccion, String tipoServicio, String prefijoGuia, boolean activo) {
        this.id = id;
        this.nombre = nombre;
        this.nit = nit;
        this.telefonoContacto = telefonoContacto;
        this.direccion = direccion;
        this.tipoServicio = tipoServicio;
        this.prefijoGuia = prefijoGuia;
        this.activo = activo;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getNit() { return nit; }
    public void setNit(String nit) { this.nit = nit; }

    public String getTelefonoContacto() { return telefonoContacto; }
    public void setTelefonoContacto(String telefonoContacto) { this.telefonoContacto = telefonoContacto; }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }

    public String getTipoServicio() { return tipoServicio; }
    public void setTipoServicio(String tipoServicio) { this.tipoServicio = tipoServicio; }

    public String getPrefijoGuia() { return prefijoGuia; }
    public void setPrefijoGuia(String prefijoGuia) { this.prefijoGuia = prefijoGuia; }

    public String obtenerPrefijoEfectivo() {
        if (prefijoGuia != null && !prefijoGuia.isBlank()) {
            return GuiaService.normalizarPrefijo(prefijoGuia);
        }
        return GuiaService.derivarPrefijoPorDefecto(nombre);
    }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    public boolean soportaEnvios() {
        return activo && (SERVICIO_ENVIO.equals(tipoServicio) || SERVICIO_AMBOS.equals(tipoServicio));
    }

    public boolean soportaRecepciones() {
        return activo && (SERVICIO_RECEPCION.equals(tipoServicio) || SERVICIO_AMBOS.equals(tipoServicio));
    }

    public void activar() {
        this.activo = true;
    }

    public void desactivar() {
        this.activo = false;
    }

    @Override
    public String toString() {
        return nombre != null ? nombre : "";
    }
}
