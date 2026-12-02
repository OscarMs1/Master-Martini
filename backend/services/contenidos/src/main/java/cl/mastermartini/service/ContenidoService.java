package cl.mastermartini.service;

import cl.mastermartini.dto.ContenidoDtos.ContenidoDto;
import cl.mastermartini.dto.ContenidoDtos.ContenidoRequest;
import cl.mastermartini.model.Contenido;
import cl.mastermartini.repository.ContenidoRepository;
import java.text.Normalizer;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Fichas técnicas, recetas y cursos de "Aprende". */
@Service
public class ContenidoService {
  public static final String AUTOR_POR_DEFECTO = "Contenido académico";
  private static final Set<String> TIPOS = Set.of("TECNICA", "RECETA", "CURSO");
  /** Primero los marcados como nuevos y luego los más recientes. */
  private static final Comparator<Contenido> ORDEN =
      Comparator.comparing(Contenido::isNuevo).reversed()
          .thenComparing(Contenido::getActualizado, Comparator.reverseOrder())
          .thenComparing(Contenido::getId, Comparator.nullsLast(Comparator.naturalOrder()));

  private final ContenidoRepository contenidos;

  public ContenidoService(ContenidoRepository contenidos) {
    this.contenidos = contenidos;
  }

  public List<ContenidoDto> publicados(String tipo) {
    if (tipo != null && !tipo.isBlank() && !TIPOS.contains(tipo))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo inválido: usa TECNICA, RECETA o CURSO.");
    return contenidos.findAll().stream()
        .filter(Contenido::isPublicado)
        .filter(c -> tipo == null || tipo.isBlank() || c.getTipo().equals(tipo))
        .sorted(ORDEN)
        .map(ContenidoService::dto)
        .toList();
  }

  /** Busca por id numérico o por slug; solo contenidos publicados. */
  public ContenidoDto publicado(String idOSlug) {
    Optional<Contenido> encontrado =
        idOSlug.matches("[0-9]{1,18}") ? contenidos.findById(Long.valueOf(idOSlug)) : contenidos.findBySlug(idOSlug);
    return encontrado.filter(Contenido::isPublicado).map(ContenidoService::dto).orElseThrow(ContenidoService::noEncontrado);
  }

  public List<ContenidoDto> todos() {
    return contenidos.findAll().stream().sorted(ORDEN).map(ContenidoService::dto).toList();
  }

  @Transactional
  public ContenidoDto guardar(Long id, ContenidoRequest r) {
    Contenido c;
    Instant ahora = Instant.now();
    if (id == null) {
      c = new Contenido();
      c.setCreado(ahora);
    } else {
      c = contenidos.findById(id).orElseThrow(ContenidoService::noEncontrado);
    }
    String slug = r.slug() == null || r.slug().isBlank() ? null : r.slug();
    if (slug == null) {
      slug = id != null && c.getSlug() != null ? c.getSlug() : slugUnico(slugDesde(r.titulo()));
    } else {
      final Long propio = c.getId();
      if (contenidos.findBySlug(slug).filter(o -> !Objects.equals(o.getId(), propio)).isPresent())
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un contenido con el slug \"" + slug + "\".");
    }
    c.setSlug(slug);
    c.setTipo(r.tipo());
    c.setTitulo(r.titulo().trim());
    c.setCategoria(r.categoria().trim());
    c.setDuracion(vacioANulo(r.duracion()));
    c.setDificultad(r.dificultad());
    c.setDescripcion(r.descripcion().trim());
    c.setPasos(r.pasos().stream().map(String::trim).toList());
    c.setIngredientes(r.ingredientes() == null ? List.of() : r.ingredientes().stream().map(String::trim).toList());
    c.setProductosIds(r.productosIds() == null ? List.of() : r.productosIds().stream().distinct().toList());
    // Un administrador decidió los productos: ya no se resuelven automáticamente.
    c.setProductosPendientes(null);
    c.setImagenUrl(vacioANulo(r.imagenUrl()));
    c.setVideoUrl(vacioANulo(r.videoUrl()));
    c.setFuenteUrl(vacioANulo(r.fuenteUrl()));
    String autor = vacioANulo(r.autor());
    c.setAutor(autor == null ? AUTOR_POR_DEFECTO : autor);
    c.setNuevo(Boolean.TRUE.equals(r.nuevo()));
    c.setPublicado(r.publicado() == null || r.publicado());
    c.setActualizado(ahora);
    return dto(contenidos.saveAndFlush(c));
  }

  @Transactional
  public void eliminar(Long id) {
    if (!contenidos.existsById(id)) throw noEncontrado();
    contenidos.deleteById(id);
  }

  /** "Templado de chocolate" → "templado-de-chocolate" (sin tildes, máximo 70 caracteres). */
  public static String slugDesde(String titulo) {
    String s = Normalizer.normalize(titulo == null ? "" : titulo, Normalizer.Form.NFD)
        .replaceAll("\\p{M}", "")
        .toLowerCase(Locale.ROOT)
        .replaceAll("[^a-z0-9]+", "-")
        .replaceAll("(^-+|-+$)", "");
    if (s.length() > 70) s = s.substring(0, 70).replaceAll("-+$", "");
    return s.isEmpty() ? "contenido" : s;
  }

  private String slugUnico(String base) {
    String candidato = base;
    for (int i = 2; contenidos.existsBySlug(candidato); i++) candidato = base + "-" + i;
    return candidato;
  }

  private static String vacioANulo(String v) {
    return v == null || v.isBlank() ? null : v.trim();
  }

  private static ResponseStatusException noEncontrado() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Contenido no encontrado.");
  }

  public static ContenidoDto dto(Contenido c) {
    return new ContenidoDto(c.getId(), c.getSlug(), c.getTipo(), c.getTitulo(), c.getCategoria(),
        c.getDuracion(), c.getDificultad(), c.getDescripcion(), List.copyOf(c.getPasos()),
        List.copyOf(c.getIngredientes()), List.copyOf(c.getProductosIds()), c.getImagenUrl(),
        c.getVideoUrl(), c.getFuenteUrl(), c.getAutor(), c.isNuevo(), c.isPublicado(), c.getCreado(),
        c.getActualizado());
  }
}
