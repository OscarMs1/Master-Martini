package cl.mastermartini.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Migración idempotente al iniciar: los pedidos aprobados creados antes del seguimiento quedan en
 * RECIBIDO, y "actualizado" toma la fecha del pedido. Hibernate ya agregó las columnas (ddl update).
 */
@Component
public class EstadoPedidoMigracion implements CommandLineRunner {
  private final JdbcTemplate jdbc;

  public EstadoPedidoMigracion(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void run(String... args) {
    jdbc.update("UPDATE pedido SET estado_pedido='RECIBIDO' WHERE estado='APROBADO' AND estado_pedido IS NULL");
    jdbc.update("UPDATE pedido SET actualizado=fecha WHERE actualizado IS NULL");
  }
}
