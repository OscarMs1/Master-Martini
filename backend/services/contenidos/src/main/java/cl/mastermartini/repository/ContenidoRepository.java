package cl.mastermartini.repository;

import cl.mastermartini.model.Contenido;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContenidoRepository extends JpaRepository<Contenido, Long> {
  Optional<Contenido> findBySlug(String slug);

  boolean existsBySlug(String slug);

  List<Contenido> findByProductosPendientesIsNotNull();
}
