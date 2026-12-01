package ru.sanatorium.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.sanatorium.entity.Treatment;

import java.util.List;

/**
 * Доступ к процедурам. Поиск с фильтрами - через {@link ru.sanatorium.repository.spec.TreatmentSpecifications}.
 */
public interface TreatmentRepository extends JpaRepository<Treatment, Long>, JpaSpecificationExecutor<Treatment> {

    /**
     * @param name название процедуры
     * @return true, если процедура с таким названием уже есть (без учёта регистра)
     */
    boolean existsByNameIgnoreCase(String name);

    /**
     * То же при редактировании: сама редактируемая процедура не учитывается.
     *
     * @param name название процедуры
     * @param id   id редактируемой процедуры
     * @return true, если такое название есть у другой процедуры
     */
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /** @return все процедуры по алфавиту - для выпадающих списков */
    List<Treatment> findAllByOrderByNameAsc();
}
