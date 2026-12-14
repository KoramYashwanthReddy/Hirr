package com.hyrrapp.modules.support.attachment;

import com.hyrrapp.modules.support.attachment.entity.SupportAttachmentEntity;
import com.hyrrapp.modules.support.attachment.repository.SupportAttachmentRepository;

import java.lang.reflect.Proxy;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

final class SupportAttachmentTestRepository {

    private SupportAttachmentTestRepository() {
    }

    static SupportAttachmentRepository inMemory() {
        Map<String, SupportAttachmentEntity> store = new ConcurrentHashMap<>();
        AtomicLong ids = new AtomicLong(1);
        return (SupportAttachmentRepository) Proxy.newProxyInstance(
                SupportAttachmentRepository.class.getClassLoader(),
                new Class<?>[]{SupportAttachmentRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save", "saveAndFlush" -> {
                        SupportAttachmentEntity entity = (SupportAttachmentEntity) args[0];
                        if (entity.getId() == null) {
                            entity.setId(ids.getAndIncrement());
                        }
                        store.put(entity.getAttachmentId(), entity);
                        yield entity;
                    }
                    case "findByAttachmentId" -> Optional.ofNullable(store.get((String) args[0]));
                    case "findByTicketReferenceOrderByCreatedAtDesc" -> byTicket(store, (String) args[0]);
                    case "findByTicketReferenceAndVisibilityOrderByCreatedAtDesc" -> byTicket(store, (String) args[0]).stream()
                            .filter(e -> Objects.equals(args[1], e.getVisibility()))
                            .toList();
                    case "findByTicketReferenceAndVisibilityAndStatusOrderByCreatedAtDesc" -> byTicket(store, (String) args[0]).stream()
                            .filter(e -> Objects.equals(args[1], e.getVisibility()) && Objects.equals(args[2], e.getStatus()))
                            .toList();
                    case "findByTicketReferenceAndStatusOrderByCreatedAtDesc" -> byTicket(store, (String) args[0]).stream()
                            .filter(e -> Objects.equals(args[1], e.getStatus()))
                            .toList();
                    case "findByMessageIdAndStatus" -> store.values().stream()
                            .filter(e -> Objects.equals(args[0], e.getMessageId()) && Objects.equals(args[1], e.getStatus()))
                            .toList();
                    case "findByNoteIdAndStatus" -> store.values().stream()
                            .filter(e -> Objects.equals(args[0], e.getNoteId()) && Objects.equals(args[1], e.getStatus()))
                            .toList();
                    case "countByTicketReference" -> (long) byTicket(store, (String) args[0]).size();
                    case "countByTicketReferenceAndVisibility" -> byTicket(store, (String) args[0]).stream()
                            .filter(e -> Objects.equals(args[1], e.getVisibility()))
                            .count();
                    case "findAll" -> List.copyOf(store.values());
                    case "toString" -> "InMemorySupportAttachmentRepository";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> throw new UnsupportedOperationException("Unsupported method: " + method.getName());
                });
    }

    private static List<SupportAttachmentEntity> byTicket(Map<String, SupportAttachmentEntity> store, String ticketRef) {
        return store.values().stream()
                .filter(e -> Objects.equals(ticketRef, e.getTicketReference()))
                .sorted(Comparator.comparing(SupportAttachmentEntity::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }
}
