package cl.mastermartini.service;

import cl.mastermartini.model.Contenido;
import cl.mastermartini.repository.ContenidoRepository;
import java.text.Normalizer;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Relaciona los contenidos del seed con productos reales del catálogo buscando palabras clave en el
 * nombre (por ejemplo "cobertura" → "Cobertura de chocolate"). Es best-effort: si el catálogo no
 * responde se reintenta más tarde, y si una palabra no coincide con ningún producto se omite.
 */
@Component
public class ResolutorProductos {
  private static final Logger log = LoggerFactory.getLogger(ResolutorProductos.class);
  private final ContenidoRepository contenidos;
  private final Remote remote;
  private final String catalog;

  public ResolutorProductos(ContenidoRepository contenidos, Remote remote, @Value("${app.catalog-url}") String catalog) {
    this.contenidos = contenidos;
    this.remote = remote;
    this.catalog = catalog;
  }

  @Scheduled(initialDelay = 5000, fixedDelay = 60000)
  @Transactional
  public void resolver() {
    List<Contenido> pendientes = contenidos.findByProductosPendientesIsNotNull();
    if (pendientes.isEmpty()) return;
    List<Map<String, Object>> productos;
    try {
      productos = Arrays.asList(remote.call(catalog + "/api/v1/productos", HttpMethod.GET, null, Map[].class));
    } catch (Exception e) {
      log.info("Catálogo no disponible: los productos de los contenidos se relacionarán más tarde.");
      return;
    }
    for (Contenido c : pendientes) {
      c.setProductosIds(buscar(productos, Arrays.asList(c.getProductosPendientes().split("\\|"))));
      c.setProductosPendientes(null);
      contenidos.save(c);
    }
    log.info("Productos relacionados en {} contenidos.", pendientes.size());
  }

  /** Ids de los productos cuyo nombre contiene cada palabra clave (sin tildes ni mayúsculas). */
  static List<Long> buscar(List<Map<String, Object>> productos, List<String> claves) {
    Set<Long> ids = new LinkedHashSet<>();
    for (String clave : claves) {
      String buscada = normalizar(clave);
      if (buscada.isBlank()) continue;
      productos.stream()
          .filter(p -> !Boolean.TRUE.equals(p.get("retirado")))
          .filter(p -> p.get("nombre") != null && normalizar(p.get("nombre").toString()).contains(buscada))
          .map(p -> ((Number) p.get("id")).longValue())
          .findFirst()
          .ifPresent(ids::add);
    }
    return new ArrayList<>(ids);
  }

  static String normalizar(String s) {
    return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
  }
}
