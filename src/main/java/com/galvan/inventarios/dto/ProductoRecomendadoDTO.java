package com.galvan.inventarios.dto;

public class ProductoRecomendadoDTO {
    private Integer idProducto;
    private String nombre;
    private String descripcion;
    private Double precioVenta;
    private String imagenUrl;
    private String categoria;
    private String marca;
    private Double score;

    public ProductoRecomendadoDTO() {}

    public ProductoRecomendadoDTO(Integer idProducto, String nombre, String descripcion,
                                  Double precioVenta, String imagenUrl,
                                  String categoria, String marca, Double score) {
        this.idProducto = idProducto;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.precioVenta = precioVenta;
        this.imagenUrl = imagenUrl;
        this.categoria = categoria;
        this.marca = marca;
        this.score = score;
    }

    public Integer getIdProducto() { return idProducto; }
    public void setIdProducto(Integer idProducto) { this.idProducto = idProducto; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public Double getPrecioVenta() { return precioVenta; }
    public void setPrecioVenta(Double precioVenta) { this.precioVenta = precioVenta; }

    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public String getMarca() { return marca; }
    public void setMarca(String marca) { this.marca = marca; }

    public Double getScore() { return score; }
    public void setScore(Double score) { this.score = score; }
}