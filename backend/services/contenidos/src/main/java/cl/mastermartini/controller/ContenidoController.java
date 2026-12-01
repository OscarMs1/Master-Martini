package cl.mastermartini.controller;

import cl.mastermartini.dto.ContenidoDtos.ContenidoDto;
import cl.mastermartini.dto.ContenidoDtos.ContenidoRequest;
import cl.mastermartini.service.ContenidoService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Contenidos de "Aprende": lectura pública y administración. */
@RestController
@RequestMapping("/api/v1")
public class ContenidoController {
  private final ContenidoService service;

  public ContenidoController(ContenidoService service) {
    this.service = service;
  }

  /** Solo publicados; nuevos primero y luego por fecha de actualización. */
  @GetMapping("/contenidos")
  public List<ContenidoDto> listar(@RequestParam(required = false) String tipo) {
    return service.publicados(tipo);
  }

  /** Acepta id numérico o slug (por ejemplo v-templado). */
  @GetMapping("/contenidos/{idOSlug}")
  public ContenidoDto obtener(@PathVariable String idOSlug) {
    return service.publicado(idOSlug);
  }

  @GetMapping("/admin/contenidos")
  public List<ContenidoDto> todos() {
    return service.todos();
  }

  @PostMapping("/admin/contenidos")
  public ResponseEntity<ContenidoDto> crear(@Valid @RequestBody ContenidoRequest r) {
    ContenidoDto c = service.guardar(null, r);
    return ResponseEntity.created(URI.create("/api/v1/contenidos/" + c.slug())).body(c);
  }

  @PutMapping("/admin/contenidos/{id}")
  public ContenidoDto editar(@PathVariable Long id, @Valid @RequestBody ContenidoRequest r) {
    return service.guardar(id, r);
  }

  @DeleteMapping("/admin/contenidos/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void eliminar(@PathVariable Long id) {
    service.eliminar(id);
  }
}
