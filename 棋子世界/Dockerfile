# 棋子世界 · 云托管镜像（Render / Koyeb / Northflank 等支持 Docker 的平台通用）
FROM eclipse-temurin:17-jre-jammy

WORKDIR /app
COPY *.jar app.jar

ENV PORT=8080 \
    JAVA_OPTS="-Dfile.encoding=UTF-8 -Xmx256m -XX:MaxMetaspaceSize=110m -XX:+UseSerialGC -Xss512k"

EXPOSE 8080

# 平台通过 PORT 环境变量指定端口；--no-tunnel 关闭隧道（平台已提供 HTTPS 域名），--no-browser 不尝试开浏览器
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar ${PORT:-8080} --no-tunnel --no-browser"]
