#!/bin/bash
# Script to start the Auction System Server with proper classpath (not module path)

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
echo "Starting Auction Server..."
echo "================================"
echo "REST API: http://localhost:7070"
echo "WebSocket: tcp://localhost:7071"
echo "================================"
echo ""

java -cp "$CLASSPATH" uet.cs2043_9.group17.server.ServerMain

