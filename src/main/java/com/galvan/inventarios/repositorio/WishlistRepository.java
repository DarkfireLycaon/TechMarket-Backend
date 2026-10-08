package com.galvan.inventarios.repositorio;

import com.galvan.inventarios.modelo.Wishlist;
import com.galvan.inventarios.modelo.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface WishlistRepository extends JpaRepository<Wishlist, Long> {
    List<Wishlist> findByUsuario(Usuario usuario);
}