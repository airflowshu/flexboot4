ARG JDK_IMAGE=eclipse-temurin:25-jdk
ARG JRE_IMAGE=eclipse-temurin:25-jre

FROM ${JDK_IMAGE} AS builder

ARG FLEXBOOT4_MODULES=admin,cms,media,sms4j
ENV FLEXBOOT4_MODULES=${FLEXBOOT4_MODULES}
ENV GRADLE_USER_HOME=/root/.gradle

WORKDIR /workspace

COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
COPY flexboot4-bom ./flexboot4-bom
COPY flexboot4-core ./flexboot4-core
COPY flexboot4-admin-kernel ./flexboot4-admin-kernel
COPY flexboot4-admin-starter ./flexboot4-admin-starter
COPY flexboot4-cms-starter ./flexboot4-cms-starter
COPY flexboot4-media-starter ./flexboot4-media-starter
COPY flexboot4-sms4j-starter ./flexboot4-sms4j-starter
COPY flexboot4-bootstrap ./flexboot4-bootstrap
COPY webapp ./webapp

RUN --mount=type=cache,id=flexboot4-gradle,target=/root/.gradle \
    chmod +x ./gradlew \
    && PROXY_ARGS="" \
    && PROXY_URL="${HTTPS_PROXY:-${https_proxy:-${HTTP_PROXY:-${http_proxy:-}}}}" \
    && if [ -n "${PROXY_URL}" ]; then \
         PROXY_HOST_PORT="${PROXY_URL#*://}"; \
         PROXY_HOST_PORT="${PROXY_HOST_PORT%%/*}"; \
         PROXY_HOST="${PROXY_HOST_PORT%:*}"; \
         PROXY_PORT="${PROXY_HOST_PORT##*:}"; \
         PROXY_ARGS="-Dhttp.proxyHost=${PROXY_HOST} -Dhttp.proxyPort=${PROXY_PORT} -Dhttps.proxyHost=${PROXY_HOST} -Dhttps.proxyPort=${PROXY_PORT}"; \
         export GRADLE_OPTS="${GRADLE_OPTS:-} ${PROXY_ARGS}"; \
       fi \
    && ./gradlew :flexboot4-bootstrap:bootJar ${PROXY_ARGS} -Pflexboot4.modules="${FLEXBOOT4_MODULES}" -x test --no-daemon \
    && mkdir -p /out \
    && cp flexboot4-bootstrap/build/libs/flexboot4-bootstrap-*.jar /out/app.jar

FROM ${JRE_IMAGE} AS runtime

ENV TZ=Asia/Shanghai
ENV SPRING_PROFILES_ACTIVE=docker
ENV JAVA_OPTS=""

WORKDIR /app

COPY --from=builder /out/app.jar /app/app.jar
COPY --from=builder /workspace/webapp /app/webapp

RUN mkdir -p /data/flexboot4/files /data/flexboot4/cms-pages

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
    CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /api/admin/auth/options HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n" >&3 && head -n 1 <&3 | grep -q " 200"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java --enable-native-access=ALL-UNNAMED ${JAVA_OPTS} -jar /app/app.jar"]
