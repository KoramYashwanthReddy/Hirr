# Module 26 — Delivery Provider and Idempotency Design

## 1. Idempotency Architecture

In enterprise recruitment workflows, network instability, browser retries, or distributed message queues must never cause duplicate offer dispatches, multiple notifications, or race conditions.

### 1.1 Idempotency Key Semantics
* Clients or callers supply a mandatory `idempotencyKey` in the `OfferDeliveryRequest`.
* The uniqueness constraint is backed by the database:
  ```sql
  CREATE TABLE offer_delivery_attempts (
      ...
      idempotency_key VARCHAR(120) NOT NULL UNIQUE,
      ...
  );
  ```
* Before performing any delivery actions, `OfferDeliveryAndNegotiationService.initiateDelivery` queries:
  ```java
  Optional<OfferDeliveryAttempt> existingAttempt = offerDeliveryAttemptRepository.findByIdempotencyKey(request.getIdempotencyKey());
  if (existingAttempt.isPresent()) {
      log.info("Idempotent delivery request detected for key: {}", request.getIdempotencyKey());
      return mapDeliveryAttemptToDto(existingAttempt.get());
  }
  ```
* If a duplicate request is received, the recorded attempt is immediately returned without dispatching new emails or altering offer status.

---

## 2. Multi-Channel Communication Integration

### 2.1 Email Dispatch
* Service: `EmailCommunicationService`
* Message Template: `EmailType.OFFER_DELIVERED`
* Payload:
  * `recipientEmail`: Candidate email (or override)
  * `idempotencyKey`: Carried through to the email queue to prevent duplicate SMTP requests
  * `relatedResourceType`: `"OFFER"`
  * `relatedResourceId`: Offer ID
  * Template variables: `offerId`, `baseSalary`, `currency`, `expirationDate`, `customMessage`

### 2.2 In-App Notification
* Service: `NotificationService`
* Notification Type: `NotificationType.OFFER_DELIVERED`
* Idempotency: Prefixed with `"notif-deliv-" + idempotencyKey`
* Target user: Candidate user ID
* Resource linking: `RelatedResourceType.APPLICATION`, `applicationId`

---

## 3. Resend & Reminder Flow
* When recruiters need to follow up or resend an offer email:
  * Call `POST /api/v1/recruitment/offers/{id}/resend`
  * System requires an unexpired `EXTENDED` (or `APPROVED`) offer.
  * Attempt is recorded with `isResend = true`.
  * Email dispatched carries `isResend = true` in template variables and subject line prefix `"Reminder: Formal Employment Offer Extended"`.

