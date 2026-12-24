FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
# JVM 调优（v2.2.0，Render 免费档 512MB）：堆上限 384m 给堆外（元空间/线程栈/直接内存）留 ~128m；
# SerialGC 在小堆下开销最低（无并发 GC 线程与记忆集，省内存），校园站并发低、停顿可接受，
# 比默认 G1 更适合 512MB；MaxMetaspaceSize 防元空间无限涨挤爆容器；
# egd 用 urandom 避免熵不足时启动卡顿（BCrypt/SSL 随机数）。
ENTRYPOINT ["java", "-Xms128m", "-Xmx384m", "-XX:+UseSerialGC", "-XX:MaxMetaspaceSize=128m", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
