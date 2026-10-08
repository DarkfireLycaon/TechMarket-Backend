package com.galvan.inventarios.servicio;

import com.galvan.inventarios.dto.ProductoRecomendadoDTO;
import com.galvan.inventarios.modelo.*;
import com.galvan.inventarios.repositorio.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RecomendacionService {

    private final HistorialRepositorio historialRepo;
    private final ProductoRepositorio productoRepo;
    private final VentaRepositorio ventaRepo;
    private final DetalleVentaRepositorio detalleVentaRepo;

    public RecomendacionService(HistorialRepositorio historialRepo,
                                ProductoRepositorio productoRepo,
                                VentaRepositorio ventaRepo,
                                DetalleVentaRepositorio detalleVentaRepo) {
        this.historialRepo = historialRepo;
        this.productoRepo = productoRepo;
        this.ventaRepo = ventaRepo;
        this.detalleVentaRepo = detalleVentaRepo;
    }

    public List<ProductoRecomendadoDTO> recomendarParaUsuario(Long usuarioId, int limit) {
        List<Historial> visitas = historialRepo.findTop50ByUsuarioIdOrderByFechaVisitaDesc(usuarioId);
        List<Venta> compras = ventaRepo.findByUsuarioIdOrderByFechaDesc(usuarioId);

        Map<Integer, Double> scorePorProducto = new HashMap<>();
        Map<String, Double> scorePorCategoria = new HashMap<>();
        Map<String, Double> scorePorMarca = new HashMap<>();

        Set<Integer> productosComprados = new HashSet<>();
        Set<Integer> productosVisitados = new HashSet<>();
        Set<Integer> productosRecientes = new HashSet<>();

        // Compras del usuario
        for (Venta venta : compras) {
            List<DetalleVenta> detalles = detalleVentaRepo.findByVentaIdVenta(venta.getIdVenta());
            for (DetalleVenta detalle : detalles) {
                Producto producto = detalle.getProducto();
                if (producto == null) continue;

                Integer id = producto.getIdProducto();
                productosComprados.add(id);

                if (producto.getCategoria() != null && !producto.getCategoria().isBlank()) {
                    scorePorCategoria.merge(producto.getCategoria(), 5.0, Double::sum);
                }
                if (producto.getMarca() != null && !producto.getMarca().isBlank()) {
                    scorePorMarca.merge(producto.getMarca(), 4.0, Double::sum);
                }
            }
        }

        // Visitas del usuario
        for (Historial historial : visitas) {
            Producto producto = historial.getProducto();
            if (producto == null) continue;

            Integer id = producto.getIdProducto();
            productosVisitados.add(id);

            if (historial.getFechaVisita() != null &&
                    historial.getFechaVisita().isAfter(LocalDateTime.now().minusDays(7))) {
                productosRecientes.add(id);
            }

            if (producto.getCategoria() != null && !producto.getCategoria().isBlank()) {
                scorePorCategoria.merge(producto.getCategoria(), 2.5, Double::sum);
            }
            if (producto.getMarca() != null && !producto.getMarca().isBlank()) {
                scorePorMarca.merge(producto.getMarca(), 2.0, Double::sum);
            }
        }

        // Candidatos
        List<Producto> productos = productoRepo.findAll();

        for (Producto producto : productos) {
            Integer id = producto.getIdProducto();

            if (productosComprados.contains(id)) {
                scorePorProducto.put(id, -9999.0);
                continue;
            }

            double score = 0;

            if (producto.getCategoria() != null && !producto.getCategoria().isBlank()
                    && scorePorCategoria.containsKey(producto.getCategoria())) {
                score += scorePorCategoria.get(producto.getCategoria()) * 2.5;
            }

            if (producto.getMarca() != null && !producto.getMarca().isBlank()
                    && scorePorMarca.containsKey(producto.getMarca())) {
                score += scorePorMarca.get(producto.getMarca()) * 2.0;
            }

            if (productosVisitados.contains(id)) {
                score -= 1.0;
            }

            if (productosRecientes.contains(id)) {
                score -= 2.0;
            }

            // Peso por precio similar a lo comprado
            for (Venta venta : compras) {
                for (DetalleVenta detalle : detalleVentaRepo.findByVentaIdVenta(venta.getIdVenta())) {
                    Producto comprado = detalle.getProducto();
                    if (comprado == null || comprado.getPrecioVenta() == null || producto.getPrecioVenta() == null) continue;

                    double diferencia = Math.abs(producto.getPrecioVenta() - comprado.getPrecioVenta());
                    if (diferencia <= 200) {
                        score += 1.5;
                    }
                }
            }

            if (score > 0) {
                scorePorProducto.put(id, score);
            }
        }

        return scorePorProducto.entrySet().stream()
                .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed())
                .limit(limit)
                .map(entry -> {
                    Producto producto = productoRepo.findById(entry.getKey()).orElse(null);
                    if (producto == null) return null;

                    return new ProductoRecomendadoDTO(
                            producto.getIdProducto(),
                            producto.getNombre(),
                            producto.getDescripcion(),
                            producto.getPrecioVenta(),
                            producto.getImagenUrl(),
                            producto.getCategoria(),
                            producto.getMarca(),
                            entry.getValue()
                    );
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }
}