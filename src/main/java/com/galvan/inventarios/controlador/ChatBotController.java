package com.galvan.inventarios.controlador;



import com.galvan.inventarios.router.ChatRouter;
import com.galvan.inventarios.servicio.ChatBotService;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;


import java.util.Map;

@RestController
@RequestMapping("/api/chatbot")
@CrossOrigin(origins = "http://localhost:4200")
public class ChatBotController {
    @Autowired
    private ChatBotService chatBotService; // Asegúrate de tener esta inyección

    @Autowired
    private ChatRouter chatRouter; // Ahora inyectamos el Router, no el servicio directo

    @GetMapping("/consulta")
    public ResponseEntity responderConsulta(
            @RequestParam(name = "pregunta", required = false) String pregunta,
            @RequestParam(name = "nombre", required = false) String nombre) {

        String consulta = (pregunta != null && !pregunta.isBlank()) ? pregunta : nombre;

        if (consulta == null || consulta.isBlank()) {
            return ResponseEntity.badRequest().body("Debe enviar una pregunta válida");
        }

        String emailUsuario = "invitado@sistema.com";
        Object respuesta = chatRouter.gestionarPregunta(consulta, emailUsuario);
        return ResponseEntity.ok(respuesta);
    }

}
