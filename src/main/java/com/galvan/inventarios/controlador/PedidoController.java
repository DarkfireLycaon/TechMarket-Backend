package com.galvan.inventarios.controlador;

import com.galvan.inventarios.dto.PedidoDTO;
import com.galvan.inventarios.dto.PedidoInvitadoDTO;
import com.galvan.inventarios.dto.PedidoResumenDTO;
import com.galvan.inventarios.modelo.Pedido;
import com.galvan.inventarios.modelo.Usuario;
import com.galvan.inventarios.repositorio.UsuarioRepositorio;
import com.galvan.inventarios.servicio.PedidoServicio;
import com.galvan.inventarios.servicio.ProductoService;
import com.galvan.inventarios.servicio.StripeServicio;
import com.stripe.exception.SignatureVerificationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


 @RestController
 @RequestMapping("/api/pedidos")
 @CrossOrigin(origins = "http://localhost:4200")
public class PedidoController {

    @Autowired
    private PedidoServicio pedidoService;

    @Autowired
    private UsuarioRepositorio usuarioRepository;

    @Autowired
    private ProductoService productoService;

    // Crear pedido
    @PostMapping("/crear")
    public ResponseEntity<?> crearPedido(@RequestBody PedidoDTO pedidoDTO) {
        try {
            Usuario usuario = obtenerUsuarioActual();
            Pedido pedido = pedidoService.crearPedido(usuario, pedidoDTO);

            // Devolver solo los datos necesarios, no el objeto Pedido completo
            Map<String, Object> response = new java.util.LinkedHashMap<>();
            response.put("mensaje", "Pedido creado exitosamente");
            response.put("pedidoId", pedido.getId());
            response.put("numeroSeguimiento", pedido.getNumeroSeguimiento());
            response.put("total", pedido.getTotal());
            response.put("fecha", pedido.getFechaPedido());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            System.err.println("Error al crear pedido: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/crear-invitado")
    public ResponseEntity<?> crearPedidoInvitado(@RequestBody PedidoInvitadoDTO request) {
        try {
            PedidoServicio.PedidoInvitadoCheckout checkout = pedidoService.crearPedidoInvitado(request);
            Pedido pedido = checkout.pedido();
            return ResponseEntity.ok(Map.of(
                    "mensaje", "Pedido invitado creado; continúa en Stripe para completar el pago",
                    "pedidoId", pedido.getId(),
                    "numeroSeguimiento", pedido.getNumeroSeguimiento(),
                    "total", pedido.getTotal(),
                    "fecha", pedido.getFechaPedido(),
                    "stripeSessionId", checkout.stripeSessionId(),
                    "redirectUrl", checkout.redirectUrl()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "No se pudo crear el pedido invitado: " + e.getMessage()));
        }
    }


    // Obtener mis pedidos
    @GetMapping("/mis-pedidos")
    public ResponseEntity<?> obtenerMisPedidos() {
        Usuario usuario = obtenerUsuarioActual();
        // AHORA: Llamamos al servicio que devuelve el DTO (a prueba de bucles circulares)
        List<PedidoDTO> pedidos = pedidoService.obtenerMisPedidos(usuario.getId());

        return ResponseEntity.ok(pedidos);
    }



     // Y corrige también el detalle de pedido (si devuelves 'pedido' completo, habrá recursividad)
     @GetMapping("/{pedidoId}")
     public ResponseEntity<?> obtenerPedido(@PathVariable Long pedidoId) {
         // Si quieres evitar el error, mapea esto a un DTO detallado
         return ResponseEntity.ok(pedidoService.obtenerPedidoDTO(pedidoId));
     }

    // Cancelar pedido
    @PutMapping("/cancelar/{pedidoId}")
    public ResponseEntity<?> cancelarPedido(@PathVariable Long pedidoId) {
        try {
            pedidoService.actualizarEstado(pedidoId, "CANCELADO");

            // Respuesta simple y segura
            return ResponseEntity.ok(Map.of(
                    "mensaje", "Pedido cancelado exitosamente"
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ========== ENDPOINTS PARA ADMINISTRADORES ==========

     // Ejemplo para todos los endpoints, no solo mis-pedidos
     @GetMapping("/admin/todos")
     public ResponseEntity<List<PedidoDTO>> obtenerTodosPedidos() {
         // Debes crear este método en PedidoServicio igual que hiciste con obtenerMisPedidos
         return ResponseEntity.ok(pedidoService.obtenerTodosPedidosResumen());
     }

    @PutMapping("/admin/estado/{pedidoId}")
    public ResponseEntity<?> actualizarEstado(
            @PathVariable Long pedidoId,
            @RequestBody Map<String, String> request) {
        try {
            String nuevoEstado = request.get("estado");
            Pedido pedido = pedidoService.actualizarEstado(pedidoId, nuevoEstado);
            return ResponseEntity.ok(Map.of(
                    "mensaje", "Estado actualizado a: " + nuevoEstado,
                    "pedido", pedido
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/admin/estado/{estado}")
    public ResponseEntity<?> obtenerPedidosPorEstado(@PathVariable String estado) {
        List<Pedido> pedidos = pedidoService.obtenerPedidosPorEstado(estado);
        return ResponseEntity.ok(pedidos);
    }

    private Usuario obtenerUsuarioActual() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
    }
    @Autowired
    private StripeServicio stripeServicio;

    @PostMapping("/{pedidoId}/pagar-stripe")
    public ResponseEntity<?> iniciarPagoStripe(@PathVariable Long pedidoId) {
        try {
            Pedido pedido = pedidoService.obtenerPedido(pedidoId);

            Usuario usuarioActual = obtenerUsuarioActual();
            if (!pedido.getUsuario().getId().equals(usuarioActual.getId())) {
                return ResponseEntity.status(403).body(Map.of("error", "No autorizado"));
            }
            if (!"PENDIENTE".equals(pedido.getEstado())) {
                return ResponseEntity.badRequest().body(Map.of("error", "El pedido no está pendiente de pago"));
            }

            com.stripe.model.checkout.Session session =
                    stripeServicio.crearSesionCheckout(pedido.getTotal(), pedido.getId());

            return ResponseEntity.ok(Map.of(
                    "stripeSessionId", session.getId(),
                    "redirectUrl", session.getUrl()
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Error al iniciar el pago con Stripe: " + e.getMessage()));
        }
    }

    @PostMapping("/stripe/webhook")
    public ResponseEntity<?> recibirWebhookStripe(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String signature) {
        try {
            Optional<StripeServicio.PagoConfirmado> pago =
                    stripeServicio.verificarWebhook(payload, signature);
            if (pago.isPresent()) {
                StripeServicio.PagoConfirmado confirmado = pago.get();
                Pedido pedido = pedidoService.obtenerPedido(confirmado.pedidoId());
                long importeEsperado = StripeServicio.convertirACentimos(pedido.getTotal());
                if (!"eur".equalsIgnoreCase(confirmado.moneda())
                        || confirmado.importeCentimos() == null
                        || confirmado.importeCentimos() != importeEsperado) {
                    return ResponseEntity.badRequest().body(Map.of("error", "El importe o la moneda del pago no coincide con el pedido"));
                }
                pedidoService.confirmarPagoStripe(confirmado.pedidoId());
            }
            return ResponseEntity.ok(Map.of("mensaje", "Evento de Stripe procesado"));
        } catch (SignatureVerificationException | IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Webhook de Stripe no válido: " + e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "No se pudo procesar el webhook de Stripe: " + e.getMessage()));
        }
    }
     public Map<String, Object> obtenerResumenVentas() {
         Map<String, Object> resumen = new HashMap<>();

         // 1. Total ventas (Suma de los totales de pedidos)
         Double total = pedidoService.sumarTotalVentas();
         resumen.put("totalVentas", total != null ? total : 0.0);

         // 2. Cantidad total de pedidos
         resumen.put("cantidadPedidos", pedidoService.count());

         // 3. Ventas por día (últimos 7 días) - Esto requiere una lógica de agrupación
         // Aquí podrías llamar a un método que retorne una lista de objetos con fecha y suma
         resumen.put("ventasUltimos7Dias", pedidoService.findVentasUltimos7Dias());

         return resumen;
     }

}
