package cl.mastermartini.controller;
@org.springframework.web.bind.annotation.RestController public class AdminPedidosController{
 private final cl.mastermartini.service.PedidoService service;private final cl.mastermartini.service.EstadoPedidoService estados;
 public AdminPedidosController(cl.mastermartini.service.PedidoService service,cl.mastermartini.service.EstadoPedidoService estados){this.service=service;this.estados=estados;}
 @org.springframework.web.bind.annotation.GetMapping("/api/v1/admin/pedidos")public java.util.List<cl.mastermartini.model.Pedido> listar(){return service.todos();}
 public record CambioEstado(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="RECIBIDO|EN_PREPARACION|EN_CAMINO|LISTO_PARA_RETIRO|ENTREGADO|CANCELADO")String estado){}
 /** Cambia el seguimiento del pedido. Transición inválida: 409. Al cancelar se devuelve el stock. */
 @org.springframework.web.bind.annotation.PatchMapping("/api/v1/admin/pedidos/{id}/estado")public cl.mastermartini.model.Pedido cambiarEstado(@org.springframework.web.bind.annotation.PathVariable Long id,@jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody CambioEstado r){return estados.cambiar(id,r.estado());}
}
