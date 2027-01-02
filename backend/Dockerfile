FROM eclipse-temurin:27-jre AS extract
WORKDIR /build
COPY target/backend-*.jar foundry.jar
RUN java -Djarmode=tools -jar foundry.jar extract --layers --destination extracted

FROM eclipse-temurin:27-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=extract /build/extracted/dependencies/ ./
COPY --from=extract /build/extracted/spring-boot-loader/ ./
COPY --from=extract /build/extracted/snapshot-dependencies/ ./
COPY --from=extract /build/extracted/application/ ./
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "foundry.jar"]
