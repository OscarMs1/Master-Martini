package cl.mastermartini.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cl.mastermartini.dto.ContenidoDtos.ContenidoRequest;
import cl.mastermartini.model.Contenido;
import cl.mastermartini.repository.ContenidoRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class ContenidoServiceTest {
  private final ContenidoRepository repo = mock(ContenidoRepository.class);
  private final ContenidoService service = new ContenidoService(repo);

  private static Contenido contenido(long id, String slug, String tipo, boolean nuevo, boolean publicado, Instant fecha) {
    Contenido c = new Contenido();
    ReflectionTestUtils.setField(c, "id", id);
    c.setSlug(slug);
    c.setTipo(tipo);
    c.setTitulo("Título " + slug);
    c.setCategoria("Pastelería");
    c.setDificultad("FACIL");
    c.setDescripcion("Descripción de prueba");
    c.setPasos(List.of("Paso 1"));
    c.setNuevo(nuevo);
    c.setPublicado(publicado);
    c.setCreado(fecha);
    c.setActualizado(fecha);
    return c;
  }

  private static ContenidoRequest request(String slug, String titulo) {
    return new ContenidoRequest(slug, "RECETA", titulo, "Pastelería", "30 min", "MEDIO",
        "Descripción suficientemente larga", List.of(" Paso uno "), null, List.of(3L, 3L, 7L),
        null, "/api/v1/videos/abc.mp4", null, null, null, null);
  }

  @Test void listaSoloPublicadosConNuevosPrimeroYLuegoRecientes() {
    Instant t = Instant.parse("2026-12-01T12:00:00Z");
    when(repo.findAll()).thenReturn(List.of(
        contenido(1, "viejo", "RECETA", false, true, t.minusSeconds(100)),
        contenido(2, "oculto", "RECETA", true, false, t),
        contenido(3, "reciente", "TECNICA", false, true, t),
        contenido(4, "nuevo", "CURSO", true, true, t.minusSeconds(500))));
    assertEquals(List.of("nuevo", "reciente", "viejo"), service.publicados(null).stream().map(c -> c.slug()).toList());
    assertEquals(List.of("reciente"), service.publicados("TECNICA").stream().map(c -> c.slug()).toList());
    assertEquals(4, service.todos().size());
    var e = assertThrows(ResponseStatusException.class, () -> service.publicados("VIDEO"));
    assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
  }

  @Test void buscaPorIdOSlugYOcultaNoPublicados() {
    Instant t = Instant.now();
    when(repo.findBySlug("v-templado")).thenReturn(Optional.of(contenido(1, "v-templado", "TECNICA", true, true, t)));
    when(repo.findById(2L)).thenReturn(Optional.of(contenido(2, "borrador", "RECETA", false, false, t)));
    assertEquals(1L, service.publicado("v-templado").id());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> service.publicado("2")).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> service.publicado("no-existe")).getStatusCode());
  }

  @Test void generaSlugDesdeElTituloYEvitaChoques() {
    assertEquals("torta-de-limon-merengue", ContenidoService.slugDesde("  Torta de limón & merengue! "));
    assertEquals("contenido", ContenidoService.slugDesde("¡¿?!"));
    when(repo.existsBySlug("torta-de-limon")).thenReturn(true);
    when(repo.existsBySlug("torta-de-limon-2")).thenReturn(true);
    when(repo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    var dto = service.guardar(null, request(null, "Torta de limón"));
    assertEquals("torta-de-limon-3", dto.slug());
    assertEquals(List.of("Paso uno"), dto.pasos());
    assertEquals(List.of(3L, 7L), dto.productosIds());
    assertTrue(dto.publicado());
    assertFalse(dto.nuevo());
    assertEquals(ContenidoService.AUTOR_POR_DEFECTO, dto.autor());
    assertNotNull(dto.creado());
  }

  @Test void slugRepetidoDeOtroContenidoEsConflicto() {
    when(repo.findBySlug("r-kuchen")).thenReturn(Optional.of(contenido(5, "r-kuchen", "RECETA", false, true, Instant.now())));
    var e = assertThrows(ResponseStatusException.class, () -> service.guardar(null, request("r-kuchen", "Otra torta")));
    assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
  }

  @Test void editarConservaSlugYCreadoYDescartaProductosPendientes() {
    Instant creado = Instant.parse("2026-01-01T00:00:00Z");
    Contenido c = contenido(5, "r-kuchen", "RECETA", false, true, creado);
    c.setProductosPendientes("crema");
    when(repo.findById(5L)).thenReturn(Optional.of(c));
    when(repo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    var dto = service.guardar(5L, request(null, "Torta decorada"));
    assertEquals("r-kuchen", dto.slug());
    assertEquals(creado, dto.creado());
    assertTrue(dto.actualizado().isAfter(creado));
    assertNull(c.getProductosPendientes());
  }

  @Test void eliminarInexistenteResponde404() {
    when(repo.existsById(9L)).thenReturn(false);
    assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> service.eliminar(9L)).getStatusCode());
    verify(repo, never()).deleteById(any());
  }

  @Test void resuelveProductosPorPalabraClave() {
    var productos = List.<java.util.Map<String, Object>>of(
        java.util.Map.of("id", 1, "nombre", "Margarina para hojaldre"),
        java.util.Map.of("id", 2, "nombre", "Crema para batir"),
        java.util.Map.of("id", 3, "nombre", "Cobertura de chocolate"),
        java.util.Map.of("id", 4, "nombre", "Cobertura retirada", "retirado", true));
    assertEquals(List.of(3L, 2L), ResolutorProductos.buscar(productos, List.of("COBERTURA", "manteca de cacao", "crema para batir")));
    assertEquals(List.of(), ResolutorProductos.buscar(productos, List.of("brillo")));
  }
}
