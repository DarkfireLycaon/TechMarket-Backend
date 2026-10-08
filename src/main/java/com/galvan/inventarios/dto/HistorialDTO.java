package com.galvan.inventarios.dto;

import java.time.LocalDateTime;

public class HistorialDTO {

    private Integer idProducto;
    private String nombre;
    private Double precioVenta;
    private String imagenUrl;
    private LocalDateTime fechaVisita;

    public HistorialDTO() {
    }

    public HistorialDTO(Integer idProducto, String nombre, Double precioVenta, String imagenUrl, LocalDateTime fechaVisita) {
        this.idProducto = idProducto;
        this.nombre = nombre;
        this.precioVenta = precioVenta;
        this.imagenUrl = imagenUrl;
        this.fechaVisita = fechaVisita;
    }

    public Integer getIdProducto() {
        return idProducto;
    }

    public void setIdProducto(Integer idProducto) {
        this.idProducto = idProducto;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Double getPrecioVenta() {
        return precioVenta;
    }

    public void setPrecioVenta(Double precioVenta) {
        this.precioVenta = precioVenta;
    }

    public String getImagenUrl() {
        return imagenUrl;
    }

    public void setImagenUrl(String imagenUrl) {
        this.imagenUrl = imagenUrl;
    }

    public LocalDateTime getFechaVisita() {
        return fechaVisita;
    }

    public void setFechaVisita(LocalDateTime fechaVisita) {
        this.fechaVisita = fechaVisita;
    }
}