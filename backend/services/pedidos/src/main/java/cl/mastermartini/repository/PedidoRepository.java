package cl.mastermartini.repository;

import cl.mastermartini.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
  java.util.List<Pedido> findByUsuarioIdOrderByFechaDesc(Long usuarioId);

  boolean existsByRequestKey(String requestKey);

  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @org.springframework.data.jpa.repository.Query("select p from Pedido p where p.id = :id")
  java.util.Optional<Pedido> bloquear(@org.springframework.data.repository.query.Param("id") Long id);
}
