# syntax=docker/dockerfile:1

# ---------- build stage ----------
# Full JDK, needed to compile. Matches java.version=24 in pom.xml.
FROM eclipse-temurin:24-jdk AS build
WORKDIR /app

# Copy the wrapper and POM before the sources so dependency resolution lands in
# its own cached layer — it only re-runs when pom.xml actually changes, not on
# every source edit.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# backend/mvnw is checked out with CRLF on Windows. A CR in the shebang makes
# Linux report "bad interpreter: /bin/sh^M". .gitattributes now normalizes this,
# but strip CRs anyway so the build never depends on a contributor's
# core.autocrlf setting.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

# This wrapper is distributionType=only-script, so it downloads Maven 3.9.10
# itself rather than shipping a jar. Slow once, then cached.
RUN ./mvnw dependency:go-offline -B

COPY src/ src/

# Tests are skipped here deliberately: the only test is a full @SpringBootTest
# that needs a live Postgres, which does not exist during an image build.
# Run them with ./mvnw test against a running database instead.
RUN ./mvnw clean package -DskipTests -B

# ---------- runtime stage ----------
# JRE only — runs Java but cannot compile it. Noticeably smaller than the JDK,
# and carries no Maven, no source, and no dependency cache.
FROM eclipse-temurin:24-jre AS runtime
WORKDIR /app

# Containers run as root by default; drop to a restricted user.
RUN useradd --system --create-home --shell /usr/sbin/nologin spring
USER spring

COPY --from=build --chown=spring:spring /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
