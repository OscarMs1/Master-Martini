package cl.mastermartini.repository;

import cl.mastermartini.model.Asesoria;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AsesoriaRepository extends JpaRepository<Asesoria, Long> {
  List<Asesoria> findByActivaTrueOrderByIdAsc();
}
