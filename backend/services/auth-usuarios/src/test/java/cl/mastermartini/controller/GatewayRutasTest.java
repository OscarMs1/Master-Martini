package cl.mastermartini.controller;

import static cl.mastermartini.controller.GatewayController.Destino.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GatewayRutasTest {
  @Test void cadaRutaVaAlServicioCorrecto() {
    assertEquals(CONTENIDOS, GatewayController.destino("/api/v1/contenidos"));
    assertEquals(CONTENIDOS, GatewayController.destino("/api/v1/contenidos/v-templado"));
    assertEquals(CONTENIDOS, GatewayController.destino("/api/v1/asesorias"));
    assertEquals(CONTENIDOS, GatewayController.destino("/api/v1/asesorias/1/solicitudes"));
    assertEquals(CONTENIDOS, GatewayController.destino("/api/v1/admin/contenidos/4"));
    assertEquals(CONTENIDOS, GatewayController.destino("/api/v1/admin/asesorias/solicitudes/3"));
    assertEquals(PEDIDOS, GatewayController.destino("/api/v1/admin/pedidos"));
    assertEquals(PEDIDOS, GatewayController.destino("/api/v1/admin/pedidos/7/estado"));
    assertEquals(PEDIDOS, GatewayController.destino("/api/v1/pedidos/mis-pedidos"));
    assertEquals(CLASES, GatewayController.destino("/api/v1/clases"));
    assertEquals(CATALOGO, GatewayController.destino("/api/v1/admin/videos/archivo"));
    assertEquals(CATALOGO, GatewayController.destino("/api/v1/videos/templado-chocolate.mp4"));
    assertEquals(CATALOGO, GatewayController.destino("/api/v1/productos"));
    // Un prefijo parecido no debe colarse en otro servicio.
    assertEquals(CATALOGO, GatewayController.destino("/api/v1/admin/pedidosx"));
  }

  @Test void soloLaSubidaDeVideoAdmiteCuerposGrandes() {
    assertEquals(61 * 1024 * 1024, GatewayController.limiteCuerpo("/api/v1/admin/videos/archivo"));
    assertEquals(6 * 1024 * 1024, GatewayController.limiteCuerpo("/api/v1/admin/imagenes"));
    assertEquals(6 * 1024 * 1024, GatewayController.limiteCuerpo("/api/v1/admin/contenidos"));
  }
}
