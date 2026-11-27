package ru.sanatorium.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.sanatorium.dto.TreatmentForm;
import ru.sanatorium.entity.Appointment;
import ru.sanatorium.entity.AppointmentStatus;
import ru.sanatorium.entity.Treatment;
import ru.sanatorium.exception.BusinessRuleException;
import ru.sanatorium.exception.NotFoundException;
import ru.sanatorium.repository.AppointmentRepository;
import ru.sanatorium.repository.TreatmentRepository;
import ru.sanatorium.repository.spec.TreatmentSpecifications;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Справочник лечебных процедур.
 */
@Service
@Transactional(readOnly = true)
public class TreatmentService {

    private final TreatmentRepository treatmentRepository;
    private final AppointmentRepository appointmentRepository;

    public TreatmentService(TreatmentRepository treatmentRepository, AppointmentRepository appointmentRepository) {
        this.treatmentRepository = treatmentRepository;
        this.appointmentRepository = appointmentRepository;
    }

    public Treatment getById(Long id) {
        return treatmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Процедура с id=" + id + " не найдена"));
    }

    public List<Treatment> listAll() {
        return treatmentRepository.findAllByOrderByNameAsc();
    }

    /** Список различных типов процедур - для фильтра. */
    public List<String> listTypes() {
        return treatmentRepository.findAll().stream()
                .map(Treatment::getType)
                .distinct()
                .sorted()
                .toList();
    }

    public Page<Treatment> search(String name, String type, BigDecimal maxPrice, Pageable pageable) {
        return treatmentRepository.findAll(TreatmentSpecifications.filter(name, type, maxPrice), pageable);
    }

    @Transactional
    public Treatment create(TreatmentForm form) {
        String name = form.getName().trim();
        if (treatmentRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessRuleException("Процедура «" + name + "» уже существует");
        }
        Treatment t = new Treatment();
        apply(t, form, name);
        return treatmentRepository.save(t);
    }

    @Transactional
    public Treatment update(Long id, TreatmentForm form) {
        Treatment t = getById(id);
        String name = form.getName().trim();
        if (treatmentRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessRuleException("Процедура «" + name + "» уже существует");
        }
        // Длительность менять можно всегда: она сохраняется в каждой записи при оформлении, поэтому
        // уже оформленные записи остаются со своей длительностью, а новая действует для новых записей.
        apply(t, form, name);
        return treatmentRepository.save(t);
    }

    /**
     * Удаление процедуры. Если на неё есть не отменённые записи (предстоящие или проведённые) - удалять нельзя.
     * Если все записи отменены, они удаляются вместе с процедурой.
     * @return сколько отменённых записей удалено
     */
    @Transactional
    public int delete(Long id) {
        Treatment t = getById(id);
        if (appointmentRepository.existsByTreatmentIdAndStatusNot(id, AppointmentStatus.CANCELLED)) {
            throw new BusinessRuleException("Нельзя удалить процедуру: на неё есть записи (запланированные или проведённые). "
                    + "Удалить можно, только если все записи на процедуру отменены.");
        }
        List<Appointment> cancelled = appointmentRepository.findByTreatmentId(id);
        appointmentRepository.deleteAll(cancelled);
        treatmentRepository.delete(t);
        return cancelled.size();
    }

    /** Число отменённых записей по каждой процедуре: id процедуры -> количество (для подтверждения удаления). */
    public Map<Long, Long> cancelledAppointmentCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : appointmentRepository.countByTreatmentWithStatus(AppointmentStatus.CANCELLED)) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static void apply(Treatment t, TreatmentForm form, String name) {
        t.setName(name);
        t.setType(form.getType().trim());
        t.setDurationMinutes(form.getDurationMinutes());
        t.setPrice(form.getPrice());
        t.setContraindications(form.getContraindications() == null ? null : form.getContraindications().trim());
    }
}
