FROM eclipse-temurin:24-jre AS runtime
WORKDIR /app
RUN apt-get update \
    && apt-get upgrade -y --no-install-recommends \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /tmp/rds-certs \
    && curl -fsSL https://truststore.pki.rds.amazonaws.com/ap-south-1/ap-south-1-bundle.pem -o /tmp/rds-certs/ap-south-1-bundle.pem \
    && csplit -s -z -f /tmp/rds-certs/rds-ca- /tmp/rds-certs/ap-south-1-bundle.pem '/-----BEGIN CERTIFICATE-----/' '{*}' \
    && for cert in /tmp/rds-certs/rds-ca-*; do \
         keytool -importcert -noprompt -trustcacerts -cacerts -storepass changeit -alias "aws-rds-$(basename "$cert")" -file "$cert"; \
       done \
    && rm -rf /tmp/rds-certs \
    && addgroup --gid 10001 app \
    && adduser --uid 10001 --ingroup app --disabled-password --gecos "" app
COPY --chown=10001:10001 target/task-management-api-*.jar app.jar
USER 10001
ENV SERVER_PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 CMD ["curl", "-fsS", "http://127.0.0.1:8080/actuator/health"]
ENTRYPOINT ["java", "-XX:InitialRAMPercentage=25", "-XX:MaxRAMPercentage=60", "-XX:MaxMetaspaceSize=160m", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
