# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /repo
COPY . .
RUN mkdir -p /repo/frontend/dist
WORKDIR /repo/backend
RUN mvn -q -DskipTests -pl olivecollect-api -am package

FROM icr.io/appcafe/open-liberty:full-java21-openj9-ubi-minimal
COPY --chown=1001:0 backend/olivecollect-api/src/main/liberty/config/server.xml /config/server.xml
COPY --chown=1001:0 --from=build /repo/backend/olivecollect-api/target/olivecollect-api.war /config/apps/olivecollect-api.war
ENV http_port=9081
EXPOSE 9081