package com.alquilaperu.backend.config;

import com.alquilaperu.backend.model.Contract;
import com.alquilaperu.backend.model.Contract.ScheduleEntry;
import com.alquilaperu.backend.model.Payment;
import com.alquilaperu.backend.repository.ContractRepository;
import com.alquilaperu.backend.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * Tarea programada: marca como vencido lo que tenga fecha pasada.
 *   - Payment status 'pending' con dueIso < hoy → 'overdue'
 *   - ScheduleEntry PENDING con dueDateIso < hoy → OVERDUE
 *
 * Corre al arrancar y cada hora.
 */
@Component
public class OverdueScheduler {

    private static final Logger log = LoggerFactory.getLogger(OverdueScheduler.class);

    private final PaymentRepository paymentRepository;
    private final ContractRepository contractRepository;

    public OverdueScheduler(PaymentRepository paymentRepository, ContractRepository contractRepository) {
        this.paymentRepository = paymentRepository;
        this.contractRepository = contractRepository;
    }

    @Scheduled(fixedRate = 3_600_000, initialDelay = 10_000) // cada hora, +10s tras arranque
    public void markOverdue() {
        try {
            String today = LocalDate.now().toString();
            int payments = markOverduePayments(today);
            int installments = markOverdueInstallments(today);
            if (payments > 0 || installments > 0) {
                log.info("OverdueScheduler: {} pagos + {} cuotas marcados OVERDUE", payments, installments);
            }
        } catch (Exception e) {
            log.warn("OverdueScheduler error: {}", e.getMessage());
        }
    }

    private int markOverduePayments(String today) {
        int n = 0;
        for (Payment p : paymentRepository.findByStatus("pending")) {
            String dueIso = p.getDueIso();
            if (dueIso != null && dueIso.compareTo(today) < 0) {
                p.setStatus("overdue");
                paymentRepository.save(p);
                n++;
            }
        }
        return n;
    }

    private int markOverdueInstallments(String today) {
        int n = 0;
        for (Contract c : contractRepository.findAll()) {
            List<ScheduleEntry> schedule = c.getPaymentSchedule();
            if (schedule == null) continue;
            boolean changed = false;
            for (ScheduleEntry e : schedule) {
                if ("PENDING".equals(e.getStatus()) && e.getDueDateIso() != null
                        && e.getDueDateIso().compareTo(today) < 0) {
                    e.setStatus("OVERDUE");
                    changed = true;
                    n++;
                }
            }
            if (changed) contractRepository.save(c);
        }
        return n;
    }
}
