-- Spring Security reconstructs the verified credential from the original CBOR.
ALTER TABLE authenticators ADD COLUMN webauthn_attestation BYTEA;
