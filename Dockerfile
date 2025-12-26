# --- Estágio 1: Build (Compilação) ---
# Usa uma imagem com Maven e JDK para compilar o projeto
FROM maven:3.9.6-eclipse-temurin-17 AS build

# Define o diretório de trabalho dentro do container
WORKDIR /app

# Copia apenas o arquivo de dependências primeiro
COPY pom.xml .

ENV MAVEN_OPTS="--add-exports jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED \
                --add-exports jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED \
                --add-exports jdk.compiler/com.sun.tools.javac.main=ALL-UNNAMED \
                --add-exports jdk.compiler/com.sun.tools.javac.model=ALL-UNNAMED \
                --add-exports jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED \
                --add-exports jdk.compiler/com.sun.tools.javac.processing=ALL-UNNAMED \
                --add-exports jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED \
                --add-exports jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED \
                --add-opens jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED \
                --add-opens jdk.compiler/com.sun.tools.javac.comp=ALL-UNNAMED"

ADD https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/latest/download/opentelemetry-javaagent.jar /app/opentelemetry-javaagent.jar

# Baixa as dependências (Isso aproveita o cache do Docker se o pom.xml não mudar)
RUN mvn dependency:go-offline

# Copia o código fonte do projeto
COPY src ./src

# Compila o projeto e gera o .jar (pula os testes para agilizar o build)
RUN mvn clean package -DskipTests

# --- Estágio 2: Run (Execução) ---
# Usa uma imagem leve (Alpine) apenas com o JRE para rodar
FROM eclipse-temurin:17-jre-jammy

# Define o diretório de trabalho
WORKDIR /app

# Copia o .jar gerado no estágio anterior para a imagem final
# O asterisco garante que pegue o jar independente da versão no nome
COPY --from=build /app/target/*.jar app.jar

COPY --from=build /app/opentelemetry-javaagent.jar /app/opentelemetry-javaagent.jar

# Expõe a porta que a aplicação usa (ajuste se não for 8080)
EXPOSE 8081

# Comando para iniciar a aplicação
ENTRYPOINT ["java","-javaagent:/app/opentelemetry-javaagent.jar", "-jar", "app.jar"]