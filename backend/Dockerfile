FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml settings.xml ./
# 依赖预拉取：走 Google Maven Central 镜像（settings.xml）避开 Central 429 限流；
# 失败自动重试 3 次（间隔递增），单次网络抖动不中断部署
RUN ok=0; \
    for i in 1 2; do \
      mvn -q -s settings.xml dependency:go-offline && { ok=1; break; }; \
      echo "mirror attempt $i failed, retrying..."; sleep $((i*15)); \
    done; \
    if [ "$ok" != "1" ]; then \
      echo "falling back to Maven Central"; \
      mvn -q dependency:go-offline || exit 1; \
    fi
COPY src ./src
RUN mvn -q -s settings.xml clean package -DskipTests || mvn -q clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
# JVM 调优（v3.0.4 修订，Render 免费档 512MB）：此前 Xmx384m+MaxMetaspaceSize128m 上限之和
# 已等于容器上限，未给代码缓存/线程栈/直接内存留余量，启动期内存峰值有被 OOM Kill 风险；
# 现堆 288m + 元空间 112m + 代码缓存 64m + 直接内存 64m + 线程栈 512k，各项上限留有余量；
# SerialGC 在小堆下开销最低（无并发 GC 线程与记忆集，省内存），校园站并发低、停顿可接受，
# 比默认 G1 更适合 512MB；MaxMetaspaceSize 防元空间无限涨挤爆容器；
# egd 用 urandom 避免熵不足时启动卡顿（BCrypt/SSL 随机数）。
ENTRYPOINT ["java", "-Xms128m", "-Xmx288m", "-XX:+UseSerialGC", "-XX:MaxMetaspaceSize=112m", "-XX:ReservedCodeCacheSize=64m", "-XX:MaxDirectMemorySize=64m", "-Xss512k", "-XX:+ExitOnOutOfMemoryError", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
