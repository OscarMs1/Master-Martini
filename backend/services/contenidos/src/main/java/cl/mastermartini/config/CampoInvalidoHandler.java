package cl.mastermartini.config;

import cl.mastermartini.service.AsesoriaService.CampoInvalido;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Reglas de negocio ligadas a un campo: mismo formato que los errores de validación. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CampoInvalidoHandler {
  @ExceptionHandler(CampoInvalido.class)
  public ResponseEntity<?> campo(CampoInvalido e) {
    return ResponseEntity.badRequest()
        .body(Map.of("message", e.getReason(), "fields", Map.of(e.getCampo(), e.getReason())));
  }
}
