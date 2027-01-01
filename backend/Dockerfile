# Imagem do backend para o Azure Container Apps (ADR-0016). Para a construir e experimentar no computador, ver
# a secção "Alojamento" do README.md.

# 1. Compilar: JDK 21 e o Gradle do projeto (gradlew). Nada desta fase vai para a imagem final.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Primeiro só os ficheiros do Gradle: enquanto não mudarem, o Docker reaproveita as dependências
# já descarregadas em vez de as ir buscar a cada deploy.
COPY gradlew build.gradle.kts settings.gradle.kts ./
COPY gradle gradle
RUN ./gradlew dependencies --no-daemon

# Os testes não correm aqui (precisam do Docker); correm no GitHub Actions em cada pull request.
COPY src src
RUN ./gradlew bootJar --no-daemon

# Separa o jar da aplicação dos das bibliotecas: arranca mais depressa do que um jar com jars
# dentro. https://docs.spring.io/spring-boot/reference/packaging/efficient.html
RUN java -Djarmode=tools -jar build/libs/*.jar extract --destination extracted \
    && mv extracted/*.jar extracted/app.jar

# 2. Correr: só o Java necessário para executar (JRE), com um utilizador sem privilégios.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -S flowtask && chown flowtask /app
USER flowtask

# As bibliotecas ficam numa camada própria, que só muda quando as dependências mudam.
COPY --from=build /app/extracted/lib lib
COPY --from=build /app/extracted/app.jar app.jar

# Arranque de treino: o backend arranca uma vez, sem base de dados, e sai logo (context.exit). A
# JVM guarda em app.jsa as classes já lidas e verificadas, para não repetir esse trabalho sempre que
# o Azure arranca uma réplica. As opções spring.* servem só para o treino não precisar do PostgreSQL.
# https://docs.spring.io/spring-boot/reference/packaging/aot-cache.html
RUN DATABASE_URL=jdbc:postgresql://localhost/treino DATABASE_USER=treino DATABASE_PASSWORD=treino \
    java -XX:ArchiveClassesAtExit=app.jsa -XX:+UseSerialGC -Dspring.context.exit=onRefresh \
    -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
    -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
    -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -jar app.jar

EXPOSE 8080

# O contentor tem pouca memória e menos de um CPU (1 GiB e 0.5 vCPU, ADR-0016):
# - MaxRAMPercentage=75: o heap usa no máximo 75% da memória; o resto fica para a própria JVM.
# - UseSerialGC: o garbage collector que gasta menos memória, adequado a um só CPU.
# - TieredStopAtLevel=1: compila o código uma só vez, sem as otimizações demoradas que só compensam
#   em servidores com muito tráfego.
# - SharedArchiveFile: usa as classes guardadas pelo arranque de treino.
# Medido com 0.1 CPU, as duas últimas reduzem o arranque de cerca de 4 minutos e meio para pouco mais de 1 minuto.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-XX:SharedArchiveFile=app.jsa", "-jar", "app.jar"]
