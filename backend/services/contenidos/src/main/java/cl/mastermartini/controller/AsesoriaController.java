package cl.mastermartini.controller;

import cl.mastermartini.dto.AsesoriaDtos.*;
import cl.mastermartini.service.AsesoriaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Asesorías y solicitudes. El nombre y el correo del cliente los envía el gateway en las cabeceras
 * X-User-Name y X-User-Email (codificadas como URL), tomados de la cuenta con sesión iniciada.
 */
@RestController
@RequestMapping("/api/v1")
public class AsesoriaController {
  private final AsesoriaService service;

  public AsesoriaController(AsesoriaService service) {
    this.service = service;
  }

  @GetMapping("/asesorias")
  public List<AsesoriaDto> activas() {
    return service.activas();
  }

  @PostMapping("/asesorias/{id}/solicitudes")
  @ResponseStatus(HttpStatus.CREATED)
  public SolicitudDto solicitar(@PathVariable Long id, @Valid @RequestBody SolicitudRequest r, HttpServletRequest request) {
    return service.solicitar(id, r, cabecera(request, "X-User-Name"), cabecera(request, "X-User-Email"));
  }

  @GetMapping("/asesorias/mis-solicitudes")
  public List<SolicitudDto> propias() {
    return service.propias();
  }

  @PostMapping("/asesorias/solicitudes/{id}/cancelar")
  public SolicitudDto cancelar(@PathVariable Long id) {
    return service.cancelarPropia(id);
  }

  @GetMapping("/admin/asesorias")
  public List<AsesoriaDto> todas() {
    return service.todas();
  }

  @PostMapping("/admin/asesorias")
  @ResponseStatus(HttpStatus.CREATED)
  public AsesoriaDto crear(@Valid @RequestBody AsesoriaRequest r) {
    return service.guardar(null, r);
  }

  @PutMapping("/admin/asesorias/{id}")
  public AsesoriaDto editar(@PathVariable Long id, @Valid @RequestBody AsesoriaRequest r) {
    return service.guardar(id, r);
  }

  /** Si la asesoría tiene solicitudes se desactiva en lugar de borrarse. */
  @DeleteMapping("/admin/asesorias/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void eliminar(@PathVariable Long id) {
    service.eliminar(id);
  }

  @GetMapping("/admin/asesorias/solicitudes")
  public List<SolicitudDto> solicitudes(@RequestParam(required = false) String estado) {
    return service.solicitudes(estado);
  }

  @PatchMapping("/admin/asesorias/solicitudes/{id}")
  public SolicitudDto actualizar(@PathVariable Long id, @Valid @RequestBody CambioEstadoSolicitud r) {
    return service.actualizar(id, r);
  }

  private static String cabecera(HttpServletRequest request, String nombre) {
    String valor = request.getHeader(nombre);
    if (valor == null) return null;
    try {
      return URLDecoder.decode(valor, StandardCharsets.UTF_8);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
