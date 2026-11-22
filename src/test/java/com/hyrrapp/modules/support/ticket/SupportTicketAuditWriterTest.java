package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketAuditEntity;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketAuditRepository;
import com.hyrrapp.modules.support.ticket.service.SupportTicketAuditWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SupportTicketAuditWriterTest {
    private JdbcTemplate jdbc;
    private SupportTicketAuditRepository repository;
    private SupportTicketAuditWriter transactionalWriter;

    @BeforeEach
    void setUpTransactionBackedWriter() {
        var dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:support_audit_" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE support_ticket_audits (audit_id VARCHAR(64) PRIMARY KEY)");
        repository = mock(SupportTicketAuditRepository.class);
        when(repository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            SupportTicketAuditEntity event = invocation.getArgument(0);
            jdbc.update("INSERT INTO support_ticket_audits (audit_id) VALUES (?)", event.getAuditId());
            return event;
        });

        PlatformTransactionManager transactionManager = new DataSourceTransactionManager(dataSource);
        ProxyFactory proxyFactory = new ProxyFactory(new SupportTicketAuditWriter(repository));
        proxyFactory.addAdvice(new TransactionInterceptor(
                transactionManager, new AnnotationTransactionAttributeSource()));
        transactionalWriter = (SupportTicketAuditWriter) proxyFactory.getProxy();
    }

    @Test
    void securityEventsUseAnIndependentCommitBoundary() throws Exception {
        var method = SupportTicketAuditWriter.class.getMethod("writeSecurityEvent", SupportTicketAuditEntity.class);
        assertThat(method.getAnnotation(Transactional.class).propagation()).isEqualTo(Propagation.REQUIRES_NEW);
    }

    @Test
    void writerPersistsTheAuditEvent() {
        SupportTicketAuditRepository repository = mock(SupportTicketAuditRepository.class);
        SupportTicketAuditWriter writer = new SupportTicketAuditWriter(repository);
        SupportTicketAuditEntity event = new SupportTicketAuditEntity();

        writer.writeSecurityEvent(event);

        verify(repository).save(event);
    }

    @Test
    void securityAuditCommitSurvivesCallerRollback() {
        SupportTicketAuditEntity event = new SupportTicketAuditEntity();
        event.setAuditId(java.util.UUID.randomUUID().toString());
        TransactionTemplate callerTransaction = new TransactionTemplate(
                new DataSourceTransactionManager(((DriverManagerDataSource) jdbc.getDataSource())));
        callerTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);

        callerTransaction.execute(status -> {
            transactionalWriter.writeSecurityEvent(event);
            status.setRollbackOnly();
            return null;
        });

        assertThat(jdbc.queryForObject("SELECT count(*) FROM support_ticket_audits WHERE audit_id = ?",
                Integer.class, event.getAuditId())).isEqualTo(1);
    }
}
