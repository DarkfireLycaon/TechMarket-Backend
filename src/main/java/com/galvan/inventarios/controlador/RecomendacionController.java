package com.galvan.inventarios.controlador;

import com.galvan.inventarios.dto.ProductoRecomendadoDTO;
import com.galvan.inventarios.servicio.RecomendacionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RecomendacionController {

    private final RecomendacionService recomendacionService;

    public RecomendacionController(RecomendacionService recomendacionService) {
        this.recomendacionService = recomendacionService;
    }

    @GetMapping("/dashboard/recomendaciones/{usuarioId}")
    public ResponseEntity<List<ProductoRecomendadoDTO>> getRecomendaciones(@PathVariable Long usuarioId) {
        return ResponseEntity.ok(recomendacionService.recomendarParaUsuario(usuarioId, 6));
    }
}
