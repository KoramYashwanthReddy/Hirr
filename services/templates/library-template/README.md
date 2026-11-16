# HirrApp Library Template

Canonical reusable Java 21 library template for the HirrApp ecosystem.

## Design Rules
1. **Packaging**: Standard JAR (`<packaging>jar</packaging>`).
2. **No Fat JAR**: Does NOT use `spring-boot-maven-plugin` to prevent packaging as an executable application.
3. **No Embedded Server**: Does not introduce Tomcat or Undertow into dependent runtimes.
4. **Minimal Dependencies**: Only standard logging and utility dependencies.

## Build and Test
```bash
mvn clean test
```


