FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml settings.xml ./
# 依赖预拉取：走 Google Maven Central 镜像（settings.xml）避开 Central 429 限流；
# 失败自动重试 3 次（间隔递增），单次网络抖动不中断部署
RUN ok=0; \
    for i in 1 2 3; do \
      mvn -q -s settings.xml dependency:go-offline && { ok=1; break; }; \
      echo "mirror attempt $i failed, retrying..."; sleep $((i*20)); \
    done; \
    if [ "$ok" != "1" ]; then echo "dependency fetch failed after 3 mirror retries"; exit 1; fi
COPY src ./src
# package 同样只走镜像重试 3 次，不再回退直连 Central（Central 429 是历次部署失败嫌疑之一）
RUN ok=0; \
    for i in 1 2 3; do \
      mvn -q -s settings.xml clean package -DskipTests && { ok=1; break; }; \
      echo "package attempt $i failed, retrying..."; sleep $((i*20)); \
    done; \
    if [ "$ok" != "1" ]; then echo "package failed after 3 mirror retries"; exit 1; fi

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
# JVM 调优（v3.0.5 修订，Render 免费档 512MB）：v3.0.4 堆288+元空间112+代码缓存64+直接64=528m
# 上限和已超容器上限，且类增多后元空间112m可能爆；现堆256+元空间144+代码缓存32+直接16=448m，
# 给线程栈/JVM自身留约64m余量；Xms64m 降低启动期内存峰值。
# SerialGC 在小堆下开销最低（无并发 GC 线程与记忆集，省内存），校园站并发低、停顿可接受，
# 比默认 G1 更适合 512MB；MaxMetaspaceSize 防元空间无限涨挤爆容器；
# egd 用 urandom 避免熵不足时启动卡顿（BCrypt/SSL 随机数）。
ENTRYPOINT ["java", "-Xms64m", "-Xmx256m", "-XX:+UseSerialGC", "-XX:MaxMetaspaceSize=144m", "-XX:ReservedCodeCacheSize=32m", "-XX:MaxDirectMemorySize=16m", "-Xss512k", "-XX:+ExitOnOutOfMemoryError", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
