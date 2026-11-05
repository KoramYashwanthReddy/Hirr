# API Versioning and Deprecation Strategy

## 1. Versioning Mechanism
HirrApp utilizes URI path versioning for major version transitions:
* Current Active Version: `/api/v1/...`
* Legacy Compatibility: Intercepted via `LegacyMonolithDeprecationFilter.java` and `ApiDeprecationInterceptor.java`.

## 2. Deprecation Policy
When an endpoint is marked `@ApiDeprecated`:
1. The server responds with standard RFC-8594 headers:
   * `Deprecation: @true`
   * `Sunset: <HttpDate>`
   * `Link: </api/v2/replacement>; rel="successor-version"`
2. A minimum 90-day grace period is enforced prior to breaking schema alterations.
3. Telemetry is emitted to Prometheus metric `http_deprecated_endpoint_invocations_total`.
