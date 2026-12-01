package cl.mastermartini.repository;

import cl.mastermartini.model.SolicitudAsesoria;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SolicitudAsesoriaRepository extends JpaRepository<SolicitudAsesoria, Long> {
  List<SolicitudAsesoria> findByUsuarioIdOrderByCreadoDesc(Long usuarioId);

  List<SolicitudAsesoria> findAllByOrderByCreadoDesc();

  List<SolicitudAsesoria> findByEstadoOrderByCreadoDesc(String estado);

  boolean existsByAsesoria_Id(Long asesoriaId);

  boolean existsByUsuarioIdAndAsesoria_IdAndEstadoIn(
      Long usuarioId, Long asesoriaId, Collection<String> estados);
}
