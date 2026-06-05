# ---- 建置階段：使用 Maven 編譯打包 ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# 先複製 pom 並下載相依，加速後續快取
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# 複製原始碼並打包（略過測試以加快建置）
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---- 執行階段：精簡 JRE 映像 ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/seating-system.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
