package com.galvan.inventarios.servicio;

import com.galvan.inventarios.dto.PedidoDTO;
import com.galvan.inventarios.dto.PedidoInvitadoDTO;
import com.galvan.inventarios.modelo.*;
import com.galvan.inventarios.repositorio.*;
import com.stripe.exception.StripeException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class PedidoServicio {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Autowired
    private PedidoRepositorio pedidoRepository;

    @Autowired
    private CarritoRepositorio carritoRepository;

    @Autowired
    private ProductoRepositorio productoRepository;

    @Autowired
    private UsuarioRepositorio usuarioRepository;

    @Autowired
    private StripeServicio stripeServicio;

    // ==========================================================================
    // LÓGICA DE NEGOCIO (ENTIDADES PURAS)
    // ==========================================================================

    /**
     * Crear pedido a partir del carrito de compras actual del usuario
     */
    @Transactional
    public Pedido crearPedido(Usuario usuario, PedidoDTO pedidoDTO) {
        Carrito carrito = carritoRepository.findByUsuario(usuario)
                .orElseThrow(() -> new RuntimeException("Carrito no encontrado"));

        // 2. DEBUG CRUCIAL: Muestra cuántos items lee realmente de la BD
        System.out.println("DEBUG: Ítems recuperados de BD: " + carrito.getItems().size());

        if (carrito.getItems().isEmpty()) {
            throw new RuntimeException("No hay productos en el carrito");
        }

        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario);
        pedido.setFechaPedido(LocalDateTime.now());
        pedido.setEstado("PENDIENTE");
        pedido.setDireccionEnvio(pedidoDTO.getDireccionEnvio());
        pedido.setMetodoPago(pedidoDTO.getMetodoPago());
        pedido.setNumeroSeguimiento(generarNumeroSeguimiento());

        double total = 0.0;

        for (CarritoItem carritoItem : carrito.getItems()) {
            Producto producto = carritoItem.getProducto();

            if (producto.getStock() < carritoItem.getCantidad()) {
                throw new RuntimeException("Stock insuficiente para: " + producto.getNombre());
            }

            producto.reducirStock(carritoItem.getCantidad());
            productoRepository.save(producto);

            PedidoItem pedidoItem = new PedidoItem();
            pedidoItem.setPedido(pedido);
            pedidoItem.setProducto(producto);
            pedidoItem.setCantidad(carritoItem.getCantidad());
            pedidoItem.setPrecioUnitario(carritoItem.getPrecioUnitario());
            pedidoItem.setSubtotal(carritoItem.getSubtotal());

            pedido.getItems().add(pedidoItem);
            total += carritoItem.getSubtotal();
        }

        pedido.setTotal(total);
        Pedido nuevoPedido = pedidoRepository.save(pedido);

        carrito.getItems().clear();
        carrito.setTotal(0.0);
        carritoRepository.save(carrito);

        return nuevoPedido;
    }

    @Transactional(rollbackFor = Exception.class)
    public PedidoInvitadoCheckout crearPedidoInvitado(PedidoInvitadoDTO request) throws StripeException {
        validarPedidoInvitado(request);

        Map<Integer, Integer> cantidadesPorProducto = new LinkedHashMap<>();
        for (PedidoInvitadoDTO.Articulo articulo : request.getItems()) {
            try {
                cantidadesPorProducto.merge(articulo.getProductoId(), articulo.getCantidad(), Math::addExact);
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("La cantidad solicitada es demasiado grande", e);
            }
        }

        Pedido pedido = new Pedido();
        pedido.setFechaPedido(LocalDateTime.now());
        pedido.setEstado("PENDIENTE");
        pedido.setMetodoPago("STRIPE");
        pedido.setDireccionEnvio(request.getDireccionEnvio().trim());
        pedido.setNombreContacto(request.getNombre().trim());
        pedido.setEmailContacto(request.getEmail().trim().toLowerCase());
        pedido.setTelefonoContacto(request.getTelefono().trim());
        pedido.setNumeroSeguimiento(generarNumeroSeguimiento());

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Integer, Integer> linea : cantidadesPorProducto.entrySet()) {
            Producto producto = productoRepository.findById(linea.getKey())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Producto no encontrado: " + linea.getKey()));
            int cantidad = linea.getValue();
            if (!Boolean.TRUE.equals(producto.getDisponible()) || producto.getStock() == null
                    || producto.getStock() < cantidad) {
                throw new IllegalArgumentException(
                        "Stock insuficiente o producto no disponible: " + producto.getNombre());
            }

            Double precio = Boolean.TRUE.equals(producto.getEsOferta())
                    && producto.getPrecioOferta() != null
                    && producto.getPrecioOferta() > 0
                    ? producto.getPrecioOferta()
                    : producto.getPrecioVenta();
            if (precio == null || !Double.isFinite(precio) || precio <= 0) {
                throw new IllegalArgumentException("Precio no válido para el producto: " + producto.getNombre());
            }

            BigDecimal precioUnitario = BigDecimal.valueOf(precio).setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = precioUnitario.multiply(BigDecimal.valueOf(cantidad));
            total = total.add(subtotal);

            producto.reducirStock(cantidad);
            productoRepository.save(producto);

            PedidoItem item = new PedidoItem();
            item.setPedido(pedido);
            item.setProducto(producto);
            item.setCantidad(cantidad);
            item.setPrecioUnitario(precioUnitario.doubleValue());
            item.setSubtotal(subtotal.doubleValue());
            pedido.getItems().add(item);
        }
        pedido.setTotal(total.doubleValue());

        Pedido pedidoGuardado = pedidoRepository.save(pedido);
        com.stripe.model.checkout.Session session =
                stripeServicio.crearSesionCheckout(pedidoGuardado.getTotal(),
                        pedidoGuardado.getId(), pedidoGuardado.getEmailContacto());
        return new PedidoInvitadoCheckout(pedidoGuardado, session.getId(), session.getUrl());
    }

    private void validarPedidoInvitado(PedidoInvitadoDTO request) {
        if (request == null
                || request.getNombre() == null || request.getNombre().isBlank() || request.getNombre().length() > 120
                || request.getEmail() == null || request.getEmail().length() > 254
                || !EMAIL_PATTERN.matcher(request.getEmail().trim()).matches()
                || request.getTelefono() == null || request.getTelefono().isBlank()
                || request.getTelefono().length() > 40
                || request.getDireccionEnvio() == null || request.getDireccionEnvio().isBlank()
                || request.getDireccionEnvio().length() > 500) {
            throw new IllegalArgumentException("Nombre, email, teléfono y dirección válidos son obligatorios");
        }
        if (request.getItems() == null || request.getItems().isEmpty() || request.getItems().size() > 50) {
            throw new IllegalArgumentException("El pedido debe incluir entre 1 y 50 artículos");
        }
        for (PedidoInvitadoDTO.Articulo articulo : request.getItems()) {
            if (articulo == null || articulo.getProductoId() == null || articulo.getProductoId() <= 0
                    || articulo.getCantidad() == null || articulo.getCantidad() <= 0
                    || articulo.getCantidad() > 1000) {
                throw new IllegalArgumentException("Cada artículo debe tener productoId y cantidad válidos");
            }
        }
    }

    public record PedidoInvitadoCheckout(Pedido pedido, String stripeSessionId, String redirectUrl) {}

    public List<Pedido> obtenerPedidosUsuario(Usuario usuario) {
        return pedidoRepository.findByUsuarioIdOrderByFechaPedidoDesc(usuario.getId());
    }

    public Pedido obtenerPedido(Long pedidoId) {
        return pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
    }

    public List<Pedido> obtenerPedidosPorEstado(String estado) {
        return pedidoRepository.findByEstado(estado);
    }

    /**
     * Actualizar estado del pedido (Devuelve stock si pasa a CANCELADO)
     */
    @Transactional
    public Pedido actualizarEstado(Long pedidoId, String nuevoEstado) {
        Pedido pedido = obtenerPedido(pedidoId);
        pedido.setEstado(nuevoEstado);

        if (nuevoEstado.equals("CANCELADO") && !pedido.getEstado().equals("CANCELADO")) {
            for (PedidoItem item : pedido.getItems()) {
                Producto producto = item.getProducto();
                producto.aumentarStock(item.getCantidad());
                productoRepository.save(producto);
            }
        }

        return pedidoRepository.save(pedido);
    }

    @Transactional
    public Pedido confirmarPagoStripe(Long pedidoId) {
        Pedido pedido = obtenerPedido(pedidoId);
        if ("PAGADO".equals(pedido.getEstado()) && "STRIPE".equals(pedido.getMetodoPago())) {
            return pedido;
        }
        if (!"PENDIENTE".equals(pedido.getEstado())) {
            throw new IllegalStateException("El pedido no está pendiente de pago");
        }

        pedido.setEstado("PAGADO");
        pedido.setMetodoPago("STRIPE");
        return pedidoRepository.save(pedido);
    }

    private String generarNumeroSeguimiento() {
        return "INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }


    // ==========================================================================
    // LÓGICA DE TRANSFERENCIA DE DATOS (MAPPING A DTOs PARA ANGULAR)
    // ==========================================================================

    /**
     * Convertidor Centralizado: Mapea la entidad al DTO con los 8 campos requeridos
     */
    private PedidoDTO convertirAResumen(Pedido p) {
        return new PedidoDTO(
                p.getId(),
                p.getDireccionEnvio(),
                p.getMetodoPago(),
                p.getEstado(),
                p.getFechaPedido(),
                p.getTotal(), // ✅ Agregado el total cobrado
                p.getUsuario() != null ? p.getUsuario().getEmail()
                        : p.getEmailContacto() != null ? p.getEmailContacto() : "Usuario General",
                p.getNumeroSeguimiento() // ✅ Agregado el número de tracking
        );
    }

    /**
     * Obtiene los pedidos resumidos de un cliente específico
     */
    public List<PedidoDTO> obtenerMisPedidos(Long usuarioId) {
        return pedidoRepository.findByUsuarioIdOrderByFechaPedidoDesc(usuarioId)
                .stream()
                .map(this::convertirAResumen)
                .collect(Collectors.toList());
    }

    /**
     * Alias compatible por si lo usas en otros controladores
     */
    public List<PedidoDTO> obtenerPedidosPorUsuarioId(Long usuarioId) {
        return obtenerMisPedidos(usuarioId);
    }

    /**
     * Obtiene el listado global de pedidos formateado a DTO para el Panel de Administrador
     */
    public List<PedidoDTO> obtenerTodosPedidosResumen() {
        // Nota: Si tu repositorio no tiene 'findAllByOrderByFechaPedidoDesc', usa 'findAll()'
        return pedidoRepository.findAll()
                .stream()
                .map(this::convertirAResumen)
                .collect(Collectors.toList());
    }

    /**
     * Busca un único pedido mapeado directamente a DTO (Evita bucles infinitos en detalles)
     */
    public PedidoDTO obtenerPedidoDTO(Long pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));

        return convertirAResumen(pedido);
    }
    /**
     * Genera el resumen para el Dashboard de Administrador
     */
    public Map<String, Object> obtenerResumenParaDashboard() {
        Map<String, Object> resumen = new HashMap<>();

        // 1. Total ventas acumuladas
        Double totalVentas = pedidoRepository.sumarTotalVentas();
        resumen.put("totalVentas", totalVentas != null ? totalVentas : 0.0);

        // 2. Pedidos pendientes
        resumen.put("pedidosPendientes", pedidoRepository.countByEstado("PENDIENTE"));

        // 3. Stock crítico (lo delegamos al repositorio de productos)
        resumen.put("productosBajoStock", productoRepository.countByStockLessThan(5));

        // 4. Usuarios totales
        resumen.put("usuariosRegistrados", usuarioRepository.count());

        // 5. Categoría más vendida (usando Pageable para obtener el primero)
        // Dentro de tu metodo obtenerResumenParaDashboard()
        List<String> topCat = pedidoRepository.findTopCategoria(PageRequest.of(0, 1));
        resumen.put("categoriaTop", !topCat.isEmpty() ? topCat.get(0) : "Sin ventas");

        // 6. Tendencia semanal
        resumen.put("ventasUltimos7Dias", pedidoRepository.findVentasUltimos7Dias());

        return resumen;
    }
    // 1. Total de ventas
    public Double sumarTotalVentas() {
        Double total = pedidoRepository.sumarTotalVentas();
        return total != null ? total : 0.0;
    }

    // 2. Cantidad total de pedidos
    public long count() {
        return pedidoRepository.count();
    }

    // 3. Ventas por día (últimos 7 días)
    public List<Object[]> findVentasUltimos7Dias() {
        return pedidoRepository.findVentasUltimos7Dias();
    }
}