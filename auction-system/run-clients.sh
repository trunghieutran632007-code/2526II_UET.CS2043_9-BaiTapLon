#!/bin/bash
# Khởi N JavaFX client song song trong N cửa sổ Terminal mới.
# Hỗ trợ macOS (Terminal.app), Windows (Git Bash → cmd.exe), Linux
# (gnome-terminal / konsole / xterm).
#
# Cách dùng:
#   ./run-clients.sh            # mặc định 2 client
#   ./run-clients.sh 3          # mở 3 client
#   ./run-clients.sh 4          # mở 4 client
#
# Build + cache classpath CHỈ MỘT LẦN, sau đó các Terminal mới gọi Java trực
# tiếp — nhanh hơn nhiều so với chạy ./run-client.sh nhiều lần (mỗi lần đó
# rebuild Maven mất ~5s).

set -e
cd "$(dirname "$0")"

COUNT=${1:-2}

if ! [[ "$COUNT" =~ ^[0-9]+$ ]] || [ "$COUNT" -lt 1 ] || [ "$COUNT" -gt 10 ]; then
    echo "Usage: $0 [N]    (N từ 1 đến 10, mặc định 2)"
    exit 1
fi

echo "================================"
echo "Building project (1 lần duy nhất)..."
echo "================================"
mvn clean package -DskipTests -q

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

PROJECT_DIR="$(pwd)"
CLASSPATH="$PROJECT_DIR/target/classes${SEP}$(cat target/auction_classpath.txt)"

echo ""
echo "================================"
echo "Mở $COUNT client trong $COUNT cửa sổ Terminal..."
echo "================================"

spawn_client() {
    local i="$1"

    case "$OSTYPE" in
        darwin*)
            # macOS: dùng osascript mở Terminal.app
            local CMD="cd '$PROJECT_DIR' && echo '=== Client $i ===' && java -cp '$CLASSPATH' uet.cs2043_9.group17.Launcher"
            osascript <<EOF
tell application "Terminal"
    activate
    do script "$CMD"
end tell
EOF
            ;;

        msys*|cygwin*|win32*)
            # Windows (Git Bash): mở cmd.exe mới qua 'start'
            # pwd -W trả về đường dẫn kiểu Windows (C:\...) cần thiết cho cmd.exe
            local WIN_DIR
            WIN_DIR="$(pwd -W 2>/dev/null || pwd)"
            # MSYS_NO_PATHCONV ngăn Git Bash tự convert tham số chứa '/' sang Windows path
            MSYS_NO_PATHCONV=1 cmd.exe //c start "Client $i" //D "$WIN_DIR" \
                cmd.exe //k "java -cp \"$CLASSPATH\" uet.cs2043_9.group17.Launcher"
            ;;

        linux*)
            # Linux: thử các terminal phổ biến theo thứ tự ưu tiên
            local CMD="java -cp '$CLASSPATH' uet.cs2043_9.group17.Launcher; echo; read -p 'Press enter to close...'"
            if command -v gnome-terminal >/dev/null 2>&1; then
                gnome-terminal --working-directory="$PROJECT_DIR" --title="Client $i" \
                    -- bash -c "$CMD"
            elif command -v konsole >/dev/null 2>&1; then
                konsole --workdir "$PROJECT_DIR" -e bash -c "$CMD" &
            elif command -v xterm >/dev/null 2>&1; then
                xterm -T "Client $i" -e bash -c "cd '$PROJECT_DIR' && $CMD" &
            else
                echo "Không tìm thấy terminal emulator (gnome-terminal/konsole/xterm)."
                echo "Chạy nền, log ghi vào target/client-$i.log"
                (cd "$PROJECT_DIR" && nohup java -cp "$CLASSPATH" \
                    uet.cs2043_9.group17.Launcher > "target/client-$i.log" 2>&1 &)
            fi
            ;;

        *)
            echo "OS không được hỗ trợ: $OSTYPE"
            exit 1
            ;;
    esac
}

for i in $(seq 1 "$COUNT"); do
    spawn_client "$i"
    # Delay nhỏ để JavaFX windows xếp chồng đẹp hơn (không trùng vị trí 100%)
    sleep 0.3
done

echo ""
echo "Đã khởi $COUNT client. Đóng app bằng nút X hoặc đóng Terminal/cmd window."
