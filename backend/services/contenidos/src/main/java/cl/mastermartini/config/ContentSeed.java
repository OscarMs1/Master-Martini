package cl.mastermartini.config;

import cl.mastermartini.model.Asesoria;
import cl.mastermartini.model.Contenido;
import cl.mastermartini.repository.AsesoriaRepository;
import cl.mastermartini.repository.ContenidoRepository;
import cl.mastermartini.service.ContenidoService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga inicial idempotente: solo inserta si la tabla está vacía. Los contenidos son los que antes
 * estaban fijos en la app Android (FakeContentRepository) y conservan sus ids como slug.
 */
@Component
public class ContentSeed implements CommandLineRunner {
  private final ContenidoRepository contenidos;
  private final AsesoriaRepository asesorias;
  private final ObjectMapper mapper;

  public ContentSeed(ContenidoRepository contenidos, AsesoriaRepository asesorias, ObjectMapper mapper) {
    this.contenidos = contenidos;
    this.asesorias = asesorias;
    this.mapper = mapper;
  }

  @Override
  @Transactional
  public void run(String... args) throws Exception {
    if (contenidos.count() == 0) {
      List<Map<String, Object>> datos = leer("/contenidos.json");
      Instant base = Instant.now();
      for (int i = 0; i < datos.size(); i++) contenidos.save(contenido(datos.get(i), base.minusSeconds(i)));
    }
    if (asesorias.count() == 0) {
      for (Map<String, Object> d : leer("/asesorias.json")) {
        Asesoria a = new Asesoria();
        a.setTitulo((String) d.get("titulo"));
        a.setDescripcion((String) d.get("descripcion"));
        a.setModalidad((String) d.get("modalidad"));
        a.setDuracionMinutos(((Number) d.get("duracionMinutos")).intValue());
        a.setActiva(true);
        asesorias.save(a);
      }
    }
  }

  @SuppressWarnings("unchecked")
  static Contenido contenido(Map<String, Object> d, Instant fecha) {
    Contenido c = new Contenido();
    c.setSlug((String) d.get("slug"));
    c.setTipo((String) d.get("tipo"));
    c.setTitulo((String) d.get("titulo"));
    c.setCategoria((String) d.get("categoria"));
    c.setDuracion((String) d.get("duracion"));
    c.setDificultad((String) d.get("dificultad"));
    c.setDescripcion((String) d.get("descripcion"));
    c.setPasos((List<String>) d.get("pasos"));
    c.setIngredientes((List<String>) d.getOrDefault("ingredientes", List.of()));
    List<String> productos = (List<String>) d.getOrDefault("productos", List.of());
    // Los ids reales del catálogo se resuelven después (ResolutorProductos), por nombre.
    c.setProductosPendientes(productos.isEmpty() ? null : String.join("|", productos));
    c.setVideoUrl((String) d.get("videoUrl"));
    c.setImagenUrl((String) d.get("imagenUrl"));
    c.setFuenteUrl((String) d.get("fuenteUrl"));
    c.setAutor(Objects.requireNonNullElse((String) d.get("autor"), ContenidoService.AUTOR_POR_DEFECTO));
    c.setNuevo(Boolean.TRUE.equals(d.get("nuevo")));
    c.setPublicado(true);
    c.setCreado(fecha);
    c.setActualizado(fecha);
    return c;
  }

  private List<Map<String, Object>> leer(String recurso) throws Exception {
    try (InputStream in = ContentSeed.class.getResourceAsStream(recurso)) {
      return mapper.readValue(in, new TypeReference<>() {});
    }
  }
}
