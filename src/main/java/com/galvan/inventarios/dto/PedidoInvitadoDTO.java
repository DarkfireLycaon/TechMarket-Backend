package com.galvan.inventarios.dto;

import java.util.List;

public class PedidoInvitadoDTO {
    private String nombre;
    private String email;
    private String telefono;
    private String direccionEnvio;
    private List<Articulo> items;

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getDireccionEnvio() {
        return direccionEnvio;
    }

    public void setDireccionEnvio(String direccionEnvio) {
        this.direccionEnvio = direccionEnvio;
    }

    public List<Articulo> getItems() {
        return items;
    }

    public void setItems(List<Articulo> items) {
        this.items = items;
    }

    public static class Articulo {
        private Integer productoId;
        private Integer cantidad;

        public Integer getProductoId() {
            return productoId;
        }

        public void setProductoId(Integer productoId) {
            this.productoId = productoId;
        }

        public Integer getCantidad() {
            return cantidad;
        }

        public void setCantidad(Integer cantidad) {
            this.cantidad = cantidad;
        }
    }
}
