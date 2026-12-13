# Etapa 1: compila el jar con Maven y JDK 21
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Copiar primero solo el build permite cachear las dependencias entre builds
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline

COPY src src
RUN ./mvnw -B -q package -DskipTests

# Etapa 2: imagen final solo con el JRE y el jar
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /app/target/mano-a-mano-*.jar app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
