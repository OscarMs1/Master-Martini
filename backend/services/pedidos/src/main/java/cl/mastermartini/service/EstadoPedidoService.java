package cl.mastermartini.service;

import cl.mastermartini.model.Pedido;
import cl.mastermartini.repository.PedidoRepository;
import java.time.Instant;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Seguimiento de pedidos (estadoPedido), independiente del resultado del pago (estado).
 *
 * <p>RECIBIDO → EN_PREPARACION → EN_CAMINO (domicilio) | LISTO_PARA_RETIRO (retiro) → ENTREGADO. Se
 * puede saltar hacia adelante, nunca retroceder. CANCELADO desde cualquier estado no final; al
 * cancelar se devuelve el stock al catálogo (llamada interna idempotente).
 */
@Service
public class EstadoPedidoService {
  public static final String RECIBIDO = "RECIBIDO", EN_PREPARACION = "EN_PREPARACION", EN_CAMINO = "EN_CAMINO",
      LISTO_PARA_RETIRO = "LISTO_PARA_RETIRO", ENTREGADO = "ENTREGADO", CANCELADO = "CANCELADO";
  private static final Map<String, Integer> ORDEN = Map.of(
      RECIBIDO, 0, EN_PREPARACION, 1, EN_CAMINO, 2, LISTO_PARA_RETIRO, 2, ENTREGADO, 3);
  private static final Logger log = LoggerFactory.getLogger(EstadoPedidoService.class);

  private final PedidoRepository pedidos;
  private final Remote remote;
  private final String catalog;

  public EstadoPedidoService(PedidoRepository pedidos, Remote remote, @Value("${app.catalog-url}") String catalog) {
    this.pedidos = pedidos;
    this.remote = remote;
    this.catalog = catalog;
  }

  @Transactional
  public Pedido cambiar(Long id, String nuevo) {
    Pedido p = pedidos.bloquear(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado."));
    validar(p, nuevo);
    if (CANCELADO.equals(nuevo)) devolverStock(p);
    p.setEstadoPedido(nuevo);
    p.setActualizado(Instant.now());
    return pedidos.saveAndFlush(p);
  }

  /** Lanza 409 con un mensaje claro si la transición no está permitida. */
  static void validar(Pedido p, String nuevo) {
    if (!"APROBADO".equals(p.getEstado()))
      throw conflicto("El pago de este pedido fue rechazado: no tiene seguimiento.");
    if (!ORDEN.containsKey(nuevo) && !CANCELADO.equals(nuevo))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado de pedido desconocido: " + nuevo + ".");
    String actual = Objects.requireNonNullElse(p.getEstadoPedido(), RECIBIDO);
    if (ENTREGADO.equals(actual) || CANCELADO.equals(actual))
      throw conflicto("El pedido ya está " + (ENTREGADO.equals(actual) ? "entregado" : "cancelado") + " y no se puede modificar.");
    if (actual.equals(nuevo)) throw conflicto("El pedido ya está en estado " + nuevo + ".");
    if (CANCELADO.equals(nuevo)) return;
    boolean retiro = "retiro".equals(p.getEntrega());
    if (EN_CAMINO.equals(nuevo) && retiro)
      throw conflicto("EN_CAMINO solo aplica a pedidos con despacho a domicilio; usa LISTO_PARA_RETIRO.");
    if (LISTO_PARA_RETIRO.equals(nuevo) && !retiro)
      throw conflicto("LISTO_PARA_RETIRO solo aplica a pedidos con retiro en tienda; usa EN_CAMINO.");
    if (ORDEN.get(nuevo) <= ORDEN.get(actual))
      throw conflicto("No se puede retroceder de " + actual + " a " + nuevo + ".");
  }

  private void devolverStock(Pedido p) {
    // Idempotente en el catálogo: si se reintenta la cancelación no se suma stock dos veces.
    remote.call(catalog + "/internal/reservas/" + p.getRequestKey() + "/devolucion", HttpMethod.POST, null, Map.class);
    log.info("Stock devuelto por cancelación del pedido {}.", p.getId());
  }

  private static ResponseStatusException conflicto(String mensaje) {
    return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
  }
}
