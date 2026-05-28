#!/bin/bash
# Khởi động JavaFX client với classpath (KHÔNG dùng module-path để tránh xung
# đột với module-info.java — xem docs/CLASSPATH_VS_MODULEPATH_EXPLAINED.md).
#
# Cách dùng:
#   ./run-client.sh                  # nối tới server localhost:7070
#   API_BASE=http://192.168.1.10:7070 ./run-client.sh   # nối tới server khác

# Self-heal CRLF: nếu file này bị Git on Windows chuyển sang CRLF (autocrlf=true),
# tự strip rồi exec lại. Tránh lỗi 'bad interpreter' và line continuation gãy.
if LC_ALL=C grep -q $'\r' "$0" 2>/dev/null; then
    tr -d '\r' < "$0" > "$0.tmp" && mv "$0.tmp" "$0" && chmod +x "$0" && exec "$0" "$@"
fi

cd "$(dirname "$0")" || exit 1

echo "================================"
echo "Building project..."
echo "================================"
mvn clean package -DskipTests -q

if [ $? -ne 0 ]; then
    echo "Build failed!"
    exit 1
fi

echo ""
echo "================================"
echo "Building classpath..."
echo "================================"
mvn dependency:build-classpath -Dmdep.outputFile=target/auction_classpath.txt -q

# Windows (Git Bash/MSYS/Cygwin) dùng ';' làm classpath separator, Unix dùng ':'
case "$OSTYPE" in
    msys*|cygwin*|win32*) SEP=";" ;;
    *) SEP=":" ;;
esac

CLASSPATH="target/classes${SEP}$(cat target/auction_classpath.txt)"

echo ""
echo "================================"
echo "Starting Auction Client (JavaFX)..."
echo "================================"
echo "Server REST: ${API_BASE:-http://localhost:7070}"
echo "Server Socket: tcp://${SOCKET_HOST:-localhost}:${SOCKET_PORT:-7071}"
echo "================================"
echo ""

# Truyền API_BASE / socket.host / socket.port qua system property nếu user override
JAVA_OPTS=""
if [ -n "$API_BASE" ];    then JAVA_OPTS="$JAVA_OPTS -Dapi.base=$API_BASE"; fi
if [ -n "$SOCKET_HOST" ]; then JAVA_OPTS="$JAVA_OPTS -Dsocket.host=$SOCKET_HOST"; fi
if [ -n "$SOCKET_PORT" ]; then JAVA_OPTS="$JAVA_OPTS -Dsocket.port=$SOCKET_PORT"; fi

# Gọi Launcher (không phải Main) — tránh check "JavaFX runtime components are
# missing" khi entry class kế thừa Application mà chạy bằng classpath.
java $JAVA_OPTS -cp "$CLASSPATH" uet.cs2043_9.group17.client.Launcher
