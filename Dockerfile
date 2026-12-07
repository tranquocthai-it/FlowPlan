FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src/main ./src/main
RUN mvn -B -DskipTests compile \
    && mvn -B dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=/build/deps \
    && mvn -B dependency:copy-dependencies -DincludeScope=provided -DoutputDirectory=/build/deps

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /build/target/classes /app/classes
COPY --from=build /build/deps /app/lib
COPY --from=build /build/src/main/webapp /app/webapp

ENV PORT=8080
ENV FLOWPLAN_DATA_DIR=/app/data
EXPOSE 8080

CMD ["java", "-XX:MaxRAMPercentage=75.0", "-Dfile.encoding=UTF-8", "--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.rmi/sun.rmi.transport=ALL-UNNAMED", "-cp", "/app/classes:/app/lib/*", "com.flowplan.FlowPlanServer"]
