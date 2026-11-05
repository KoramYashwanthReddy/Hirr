/**
 * Transitional Legacy Monolith Implementation -- Superseded by independent microservice in services/.
 *
 * @deprecated As of HirrApp 2.0.0, this monolithic module is superseded by its corresponding
 *             canonical microservice {@code services/hyrrapp-recommendation-service}.
 *             Traffic should be routed via {@code hyrrapp-gateway} on port 8080.
 *             Scheduled for final decommissioning upon 100% gateway traffic cutover.
 */
@Deprecated(since = "2.0.0", forRemoval = true)
package com.hyrrapp.modules.recommendation;