package com.galvan.inventarios.controlador;

import com.galvan.inventarios.modelo.Producto;
import com.galvan.inventarios.modelo.Usuario;
import com.galvan.inventarios.modelo.Wishlist;
import com.galvan.inventarios.repositorio.ProductoRepositorio;
import com.galvan.inventarios.repositorio.UsuarioRepositorio; // 👈 Usamos el mismo repositorio que el carrito
import com.galvan.inventarios.repositorio.WishlistRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wishlist")
@CrossOrigin(origins = "http://localhost:4200")
public class WishListController {

    @Autowired
    private WishlistRepository wishlistRepository;

    @Autowired
    private UsuarioRepositorio usuarioRepositorio; // 👈 Inyección correcta

    @Autowired
    private ProductoRepositorio productoRepository;

    // 1. Obtener la wishlist del usuario autenticado actual
    @GetMapping
    public ResponseEntity<?> getWishlist() {
        try {
            Usuario usuario = obtenerUsuarioActual();
            List<Wishlist> wishlist = wishlistRepository.findByUsuario(usuario);
            return ResponseEntity.ok(wishlist);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // 2. Agregar a la wishlist (Misma lógica segura del carrito)
    @PostMapping
    public ResponseEntity<?> addToWishlist(@RequestBody Map<String, Object> request) {
        try {
            Usuario usuario = obtenerUsuarioActual();
            System.out.println("JSON recibido en Wishlist: " + request); // 👈 Añade esto
            // Soportamos tanto 'productId' como 'productoId' por seguridad
            Integer productId = null;
            if (request.get("productId") != null) {
                productId = Integer.valueOf(request.get("productId").toString());
            } else if (request.get("productoId") != null) {
                productId = Integer.valueOf(request.get("productoId").toString());
            }
            System.out.println("ID parseado en Java: " + productId); // 👈 Añade esto
            if (productId == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "Falta el ID del producto"));
            }

            Producto producto = productoRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Producto no encontrado"));

            // Evitar duplicados opcionalmente si ya existe en la wishlist
            boolean yaExiste = wishlistRepository.findByUsuario(usuario).stream()
                    .anyMatch(w -> w.getProducto().getIdProducto().equals(producto.getIdProducto()));

            if (yaExiste) {
                return ResponseEntity.ok(Map.of("mensaje", "El producto ya está en la lista de deseos"));
            }

            Wishlist wishlist = new Wishlist();
            wishlist.setUsuario(usuario);
            wishlist.setProducto(producto);

            Wishlist saved = wishlistRepository.save(wishlist);
            return ResponseEntity.ok(Map.of("mensaje", "Añadido a la lista de deseos", "wishlist", saved));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // 3. Eliminar de la wishlist por ID de producto o ID de wishlist
    @DeleteMapping("/{id}")
    public ResponseEntity<?> removeFromWishlist(@PathVariable Long id) {
        try {
            Usuario usuario = obtenerUsuarioActual();

            // Opcional: Podrías buscar si el registro pertenece al usuario por seguridad
            if (!wishlistRepository.existsById(id)) {
                return ResponseEntity.notFound().build();
            }

            wishlistRepository.deleteById(id);
            return ResponseEntity.ok(Map.of("mensaje", "Eliminado correctamente"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // Método auxiliar idéntico al de tu CarritoController
    private Usuario obtenerUsuarioActual() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return usuarioRepositorio.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
    }
}