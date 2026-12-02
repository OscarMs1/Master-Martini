package cl.mastermartini.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cl.mastermartini.model.Pedido;
import cl.mastermartini.repository.PedidoRepository;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class EstadoPedidoServiceTest {
  private final PedidoRepository pedidos = mock(PedidoRepository.class);
  private final Remote remoto = mock(Remote.class);
  private final EstadoPedidoService service = new EstadoPedidoService(pedidos, remoto, "http://catalogo:8080");

  private Pedido pedido(String pago, String entrega, String estadoPedido) {
    Pedido p = new Pedido();
    p.setEstado(pago);
    p.setEntrega(entrega);
    p.setEstadoPedido(estadoPedido);
    p.setRequestKey("01234567-89ab-cdef-0123-456789abcdef");
    when(pedidos.bloquear(1L)).thenReturn(Optional.of(p));
    when(pedidos.saveAndFlush(p)).thenReturn(p);
    return p;
  }

  private void conflicto(Pedido p, String nuevo) {
    var e = assertThrows(ResponseStatusException.class, () -> EstadoPedidoService.validar(p, nuevo));
    assertEquals(HttpStatus.CONFLICT, e.getStatusCode(), nuevo);
    assertNotNull(e.getReason());
  }

  @Test void avanzaPasoAPasoHastaEntregado() {
    Pedido p = pedido("APROBADO", "domicilio", "RECIBIDO");
    for (String estado : new String[] {"EN_PREPARACION", "EN_CAMINO", "ENTREGADO"}) {
      assertEquals(estado, service.cambiar(1L, estado).getEstadoPedido());
      assertNotNull(p.getActualizado());
    }
    verifyNoInteractions(remoto);
  }

  @Test void permiteSaltarHaciaAdelanteNuncaRetroceder() {
    Pedido p = pedido("APROBADO", "domicilio", "RECIBIDO");
    assertDoesNotThrow(() -> EstadoPedidoService.validar(p, "EN_CAMINO"));
    p.setEstadoPedido("EN_CAMINO");
    conflicto(p, "EN_PREPARACION");
    conflicto(p, "RECIBIDO");
    conflicto(p, "EN_CAMINO");
  }

  @Test void elTipoDeEntregaDefineEnCaminoORetiro() {
    conflicto(pedido("APROBADO", "retiro", "EN_PREPARACION"), "EN_CAMINO");
    conflicto(pedido("APROBADO", "domicilio", "EN_PREPARACION"), "LISTO_PARA_RETIRO");
    assertDoesNotThrow(() -> EstadoPedidoService.validar(pedido("APROBADO", "retiro", "EN_PREPARACION"), "LISTO_PARA_RETIRO"));
  }

  @Test void estadosFinalesYPagoRechazadoNoCambian() {
    conflicto(pedido("APROBADO", "domicilio", "ENTREGADO"), "CANCELADO");
    conflicto(pedido("APROBADO", "domicilio", "CANCELADO"), "RECIBIDO");
    conflicto(pedido("RECHAZADO", "domicilio", null), "EN_PREPARACION");
  }

  @Test void pedidoAntiguoSinSeguimientoSeTrataComoRecibido() {
    assertDoesNotThrow(() -> EstadoPedidoService.validar(pedido("APROBADO", "domicilio", null), "EN_PREPARACION"));
  }

  @Test void cancelarDevuelveElStockAlCatalogo() {
    pedido("APROBADO", "retiro", "LISTO_PARA_RETIRO");
    assertEquals("CANCELADO", service.cambiar(1L, "CANCELADO").getEstadoPedido());
    verify(remoto).call(eq("http://catalogo:8080/internal/reservas/01234567-89ab-cdef-0123-456789abcdef/devolucion"),
        eq(HttpMethod.POST), isNull(), eq(Map.class));
  }

  @Test void siElCatalogoFallaNoSeCancela() {
    Pedido p = pedido("APROBADO", "domicilio", "RECIBIDO");
    when(remoto.call(anyString(), any(), any(), any())).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
    assertThrows(ResponseStatusException.class, () -> service.cambiar(1L, "CANCELADO"));
    assertEquals("RECIBIDO", p.getEstadoPedido());
    verify(pedidos, never()).saveAndFlush(any());
  }

  @Test void pedidoInexistenteResponde404() {
    when(pedidos.bloquear(9L)).thenReturn(Optional.empty());
    var e = assertThrows(ResponseStatusException.class, () -> service.cambiar(9L, "EN_PREPARACION"));
    assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
  }
}
