package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.entity.InvoiceSequenceEntity;
import com.hyrrapp.modules.billing.repository.InvoiceSequenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@Slf4j
@RequiredArgsConstructor
public class InvoiceNumberGeneratorService {

    private final InvoiceSequenceRepository sequenceRepository;
    private static final DateTimeFormatter PERIOD_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");

    /**
     * Generates a concurrency-safe sequential invoice number scoped by month (e.g., INV-202610-00001).
     * Uses REQUIRES_NEW propagation to commit the counter atomically.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String generateNextInvoiceNumber() {
        String periodKey = "INV-" + LocalDateTime.now().format(PERIOD_FORMATTER);

        InvoiceSequenceEntity sequence = sequenceRepository.findBySequenceKeyForUpdate(periodKey)
                .orElseGet(() -> InvoiceSequenceEntity.builder()
                        .sequenceKey(periodKey)
                        .currentVal(0L)
                        .build());

        long nextVal = sequence.getCurrentVal() + 1;
        sequence.setCurrentVal(nextVal);
        sequenceRepository.saveAndFlush(sequence);

        String generated = String.format("%s-%05d", periodKey, nextVal);
        log.info("Generated sequential invoice number: {}", generated);
        return generated;
    }
}
