-- Invoice generation is a financial command.  These partial unique indexes
-- preserve nullable legacy fields while preventing duplicate invoices when
-- retries or concurrent workers process the same provider/business event.
CREATE UNIQUE INDEX IF NOT EXISTS uk_invoice_idempotency
    ON billing_invoices (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_invoice_event
    ON billing_invoices (billing_event_type, business_event_id)
    WHERE billing_event_type IS NOT NULL
      AND business_event_id IS NOT NULL;
