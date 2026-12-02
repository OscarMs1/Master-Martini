package cl.mastermartini.controller;
@org.springframework.web.bind.annotation.RestController public class ReservaController{
 private final cl.mastermartini.service.ReservaService service;public ReservaController(cl.mastermartini.service.ReservaService service){this.service=service;}
 @org.springframework.web.bind.annotation.PostMapping("/internal/reservas") public cl.mastermartini.dto.ReservaResponse reservar(@jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody cl.mastermartini.dto.ReservaRequest r)throws Exception{return service.reservar(r);}
 /** Pedido cancelado: devuelve el stock de la reserva (idempotente). */
 @org.springframework.web.bind.annotation.PostMapping("/internal/reservas/{key}/devolucion") public java.util.Map<String,Object> devolver(@org.springframework.web.bind.annotation.PathVariable String key)throws Exception{
  if(!key.matches("[a-fA-F0-9-]{36}"))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Clave inválida.");
  return java.util.Map.of("devuelto",service.devolver(key));}
}
