package com.uniajc.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public class Operacion {

    public static final String ENVIO = "ENVIO";
    public static final String RECEPCION = "RECEPCION";

    public static final String REGISTRADO = "REGISTRADO";
    public static final String ENTREGADO = "ENTREGADO";
    public static final String CANCELADO = "CANCELADO";

    public static final ZoneId ZONA = ZoneId.of("America/Bogota");

    private int id;
    private int idTransportadora;
    private int idUsuario;
    private String tipo;
    private String guia;
    private LocalDate fecha = LocalDate.now(ZONA);
    private LocalTime hora = LocalTime.now(ZONA).withNano(0);
    private String estado = REGISTRADO;
    private String remitente;
    private String destinatario;
    private String documentoDestinatario;
    private String telefonoDestinatario;
    private BigDecimal peso;
    private BigDecimal costo;
    private String observaciones;
    private OffsetDateTime fechaHoraEntrega;
    private String nombreReceptor;
    private String documentoReceptor;
    private Integer idUsuarioEntrega;

    public Operacion() {}

    public Operacion(int id, int idTransportadora, int idUsuario, String tipo, String guia,
                     LocalDate fecha, LocalTime hora, String estado, String remitente,
                     String destinatario, BigDecimal peso, BigDecimal costo, String observaciones) {
        this.id = id;
        this.idTransportadora = idTransportadora;
        this.idUsuario = idUsuario;
        this.tipo = tipo;
        this.guia = guia;
        this.fecha = fecha;
        this.hora = hora;
        this.estado = estado;
        this.remitente = remitente;
        this.destinatario = destinatario;
        this.peso = peso;
        this.costo = costo;
        this.observaciones = observaciones;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getIdTransportadora() { return idTransportadora; }
    public void setIdTransportadora(int idTransportadora) { this.idTransportadora = idTransportadora; }

    public int getIdUsuario() { return idUsuario; }
    public void setIdUsuario(int idUsuario) { this.idUsuario = idUsuario; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getGuia() { return guia; }
    public void setGuia(String guia) { this.guia = guia; }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }

    public LocalTime getHora() { return hora; }
    public void setHora(LocalTime hora) { this.hora = hora; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public String getRemitente() { return remitente; }
    public void setRemitente(String remitente) { this.remitente = remitente; }

    public String getDestinatario() { return destinatario; }
    public void setDestinatario(String destinatario) { this.destinatario = destinatario; }

    public String getDocumentoDestinatario() { return documentoDestinatario; }
    public void setDocumentoDestinatario(String documentoDestinatario) { this.documentoDestinatario = documentoDestinatario; }

    public String getTelefonoDestinatario() { return telefonoDestinatario; }
    public void setTelefonoDestinatario(String telefonoDestinatario) { this.telefonoDestinatario = telefonoDestinatario; }

    public BigDecimal getPeso() { return peso; }
    public void setPeso(BigDecimal peso) { this.peso = peso; }

    public BigDecimal getCosto() { return costo; }
    public void setCosto(BigDecimal costo) { this.costo = costo; }

    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }

    public OffsetDateTime getFechaHoraEntrega() { return fechaHoraEntrega; }
    public void setFechaHoraEntrega(OffsetDateTime fechaHoraEntrega) { this.fechaHoraEntrega = fechaHoraEntrega; }

    public String getNombreReceptor() { return nombreReceptor; }
    public void setNombreReceptor(String nombreReceptor) { this.nombreReceptor = nombreReceptor; }

    public String getDocumentoReceptor() { return documentoReceptor; }
    public void setDocumentoReceptor(String documentoReceptor) { this.documentoReceptor = documentoReceptor; }

    public Integer getIdUsuarioEntrega() { return idUsuarioEntrega; }
    public void setIdUsuarioEntrega(Integer idUsuarioEntrega) { this.idUsuarioEntrega = idUsuarioEntrega; }

    public boolean esEnvio() {
        return ENVIO.equals(this.tipo);
    }

    public boolean esRecepcion() {
        return RECEPCION.equals(this.tipo);
    }

    public boolean estaActiva() {
        return REGISTRADO.equals(this.estado);
    }

    public boolean puedeCambiarEstado() {
        return REGISTRADO.equals(this.estado);
    }

    public void marcarEntregado(String nombreReceptor, String documentoReceptor, int idUsuarioEntrega) {
        if (!puedeCambiarEstado()) {
            throw new IllegalStateException("Solo se puede entregar una operación en estado REGISTRADO");
        }
        if (nombreReceptor == null || nombreReceptor.isBlank()) {
            throw new IllegalArgumentException("El nombre de quien recibe es obligatorio");
        }
        if (documentoReceptor == null || documentoReceptor.isBlank()) {
            throw new IllegalArgumentException("El documento de quien recibe es obligatorio");
        }
        if (idUsuarioEntrega <= 0) {
            throw new IllegalArgumentException("El usuario que entrega es obligatorio");
        }
        this.estado = ENTREGADO;
        this.fechaHoraEntrega = OffsetDateTime.now(ZONA);
        this.nombreReceptor = nombreReceptor.trim();
        this.documentoReceptor = documentoReceptor.trim();
        this.idUsuarioEntrega = idUsuarioEntrega;
    }

    public void cancelar() {
        if (!puedeCambiarEstado()) {
            throw new IllegalStateException("Solo se puede cancelar una operación en estado REGISTRADO");
        }
        this.estado = CANCELADO;
    }

    @Override
    public String toString() {
        String g = guia != null ? guia.trim() : "";
        String dest = destinatario != null ? destinatario.trim() : "";
        return "Guía " + g + " - (" + dest + ")";
    }
}
