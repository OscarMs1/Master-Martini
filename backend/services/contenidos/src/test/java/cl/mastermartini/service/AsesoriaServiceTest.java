package cl.mastermartini.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cl.mastermartini.dto.AsesoriaDtos.*;
import cl.mastermartini.model.Asesoria;
import cl.mastermartini.model.SolicitudAsesoria;
import cl.mastermartini.repository.AsesoriaRepository;
import cl.mastermartini.repository.SolicitudAsesoriaRepository;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class AsesoriaServiceTest {
  /** Miércoles 2 de diciembre de 2026, 10:00 en Santiago. */
  private static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");
  private static final Clock RELOJ = Clock.fixed(ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, SANTIAGO).toInstant(), ZoneOffset.UTC);
  private static final LocalDate JUEVES = LocalDate.of(2026, 12, 3);

  private final AsesoriaRepository asesorias = mock(AsesoriaRepository.class);
  private final SolicitudAsesoriaRepository solicitudes = mock(SolicitudAsesoriaRepository.class);
  private final AsesoriaService service = new AsesoriaService(asesorias, solicitudes, SANTIAGO, RELOJ);
  private final Asesoria asesoria = new Asesoria();

  @BeforeEach void preparar() {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("42", "-"));
    ReflectionTestUtils.setField(asesoria, "id", 1L);
    asesoria.setTitulo("Asesoría técnica con un chef");
    asesoria.setModalidad("AMBAS");
    asesoria.setActiva(true);
    when(asesorias.findById(1L)).thenReturn(Optional.of(asesoria));
    when(solicitudes.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
  }

  @AfterEach void limpiar() { SecurityContextHolder.clearContext(); }

  private SolicitudRequest req(LocalDate fecha, String modalidad) {
    return new SolicitudRequest(fecha, "MANANA", modalidad, "+56912345678", "Quiero mejorar mi hojaldre");
  }

  private SolicitudAsesoria solicitud(String estado, long usuario) {
    SolicitudAsesoria s = new SolicitudAsesoria();
    ReflectionTestUtils.setField(s, "id", 10L);
    s.setAsesoria(asesoria);
    s.setUsuarioId(usuario);
    s.setEstado(estado);
    when(solicitudes.findById(10L)).thenReturn(Optional.of(s));
    return s;
  }

  @Test void creaSolicitudPendienteConDatosDeLaCuenta() {
    var dto = service.solicitar(1L, req(JUEVES, "VIDEOLLAMADA"), "Ana Pérez", "ana@correo.cl");
    assertEquals("PENDIENTE", dto.estado());
    assertEquals(42L, dto.usuarioId());
    assertEquals("Ana Pérez", dto.nombre());
    assertEquals("ana@correo.cl", dto.email());
    assertEquals("Asesoría técnica con un chef", dto.asesoriaTitulo());
    assertNotNull(dto.creado());
  }

  @Test void validaFechaHabilDesdeMananaHasta90Dias() {
    for (LocalDate mala : new LocalDate[] {LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 5), LocalDate.of(2027, 3, 5)}) {
      var e = assertThrows(AsesoriaService.CampoInvalido.class, () -> service.solicitar(1L, req(mala, "PRESENCIAL"), "Ana", "ana@correo.cl"));
      assertEquals("fechaPreferida", e.getCampo(), mala.toString());
    }
    assertDoesNotThrow(() -> service.validarFecha(LocalDate.of(2027, 3, 1)));
  }

  @Test void modalidadDebeSerCompatibleConLaAsesoria() {
    asesoria.setModalidad("PRESENCIAL");
    var e = assertThrows(AsesoriaService.CampoInvalido.class, () -> service.solicitar(1L, req(JUEVES, "VIDEOLLAMADA"), "Ana", "ana@correo.cl"));
    assertEquals("modalidad", e.getCampo());
  }

  @Test void asesoriaInactivaNoAceptaSolicitudesNiDuplicadas() {
    when(solicitudes.existsByUsuarioIdAndAsesoria_IdAndEstadoIn(eq(42L), eq(1L), any())).thenReturn(true);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
        () -> service.solicitar(1L, req(JUEVES, "PRESENCIAL"), "Ana", "ana@correo.cl")).getStatusCode());
    asesoria.setActiva(false);
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
        () -> service.solicitar(1L, req(JUEVES, "PRESENCIAL"), "Ana", "ana@correo.cl")).getStatusCode());
  }

  @Test void sinSesionNoSePuedeSolicitar() {
    SecurityContextHolder.clearContext();
    assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
        () -> service.solicitar(1L, req(JUEVES, "PRESENCIAL"), "Ana", "ana@correo.cl")).getStatusCode());
  }

  @Test void transicionesPermitidas() {
    assertTrue(AsesoriaService.transicionValida("PENDIENTE", "CONFIRMADA"));
    assertTrue(AsesoriaService.transicionValida("PENDIENTE", "CANCELADA"));
    assertTrue(AsesoriaService.transicionValida("CONFIRMADA", "REALIZADA"));
    assertTrue(AsesoriaService.transicionValida("CONFIRMADA", "CANCELADA"));
    assertFalse(AsesoriaService.transicionValida("PENDIENTE", "REALIZADA"));
    assertFalse(AsesoriaService.transicionValida("CONFIRMADA", "PENDIENTE"));
    assertFalse(AsesoriaService.transicionValida("REALIZADA", "CANCELADA"));
    assertFalse(AsesoriaService.transicionValida("CANCELADA", "PENDIENTE"));
  }

  @Test void adminConfirmaConNotaYLuegoMarcaRealizada() {
    solicitud("PENDIENTE", 7);
    var dto = service.actualizar(10L, new CambioEstadoSolicitud("CONFIRMADA", "Te llamamos el martes"));
    assertEquals("CONFIRMADA", dto.estado());
    assertEquals("Te llamamos el martes", dto.notaAdmin());
    assertEquals("REALIZADA", service.actualizar(10L, new CambioEstadoSolicitud("REALIZADA", null)).estado());
  }

  @Test void transicionInvalidaResponde409ConMensaje() {
    solicitud("PENDIENTE", 7);
    var e = assertThrows(ResponseStatusException.class, () -> service.actualizar(10L, new CambioEstadoSolicitud("REALIZADA", null)));
    assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
    assertTrue(e.getReason().contains("PENDIENTE"));
    solicitud("CANCELADA", 7);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
        () -> service.actualizar(10L, new CambioEstadoSolicitud("CANCELADA", "nota"))).getStatusCode());
  }

  @Test void repetirEstadoNoFinalSoloActualizaLaNota() {
    solicitud("CONFIRMADA", 7);
    var dto = service.actualizar(10L, new CambioEstadoSolicitud("CONFIRMADA", "Cambio de hora"));
    assertEquals("CONFIRMADA", dto.estado());
    assertEquals("Cambio de hora", dto.notaAdmin());
  }

  @Test void elClienteSoloCancelaSusSolicitudesActivas() {
    solicitud("CONFIRMADA", 42);
    assertEquals("CANCELADA", service.cancelarPropia(10L).estado());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.cancelarPropia(10L)).getStatusCode());
    solicitud("PENDIENTE", 99);
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> service.cancelarPropia(10L)).getStatusCode());
  }

  @Test void eliminarConSolicitudesDesactivaEnVezDeBorrar() {
    when(solicitudes.existsByAsesoria_Id(1L)).thenReturn(true);
    service.eliminar(1L);
    assertFalse(asesoria.isActiva());
    verify(asesorias, never()).delete(any());
    when(solicitudes.existsByAsesoria_Id(1L)).thenReturn(false);
    service.eliminar(1L);
    verify(asesorias).delete(asesoria);
  }

  @Test void filtroDeEstadoInvalidoResponde400() {
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> service.solicitudes("ABIERTA")).getStatusCode());
  }
}
