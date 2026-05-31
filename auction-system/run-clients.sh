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

# Self-heal CRLF: nếu file này bị Git on Windows chuyển sang CRLF (autocrlf=true),
# tự strip rồi exec lại. Tránh lỗi 'bad interpreter' và line continuation gãy.
if LC_ALL=C grep -q $'\r' "$0" 2>/dev/null; then
    tr -d '\r' < "$0" > "$0.tmp" && mv "$0.tmp" "$0" && chmod +x "$0" && exec "$0" "$@"
fi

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
            local CMD="cd '$PROJECT_DIR' && echo '=== Client $i ===' && java -cp '$CLASSPATH' uet.cs2043_9.group17.client.Launcher"
            osascript <<EOF
tell application "Terminal"
    activate
    do script "$CMD"
end tell
EOF
            ;;

        msys*|cygwin*|win32*)
            # Windows (Git Bash): sinh file .bat per client rồi mở qua 'start'.
            # Cách này tránh được lỗi nested-quotes của 'cmd //c start cmd //k "..."'
            # và đảm bảo CLASSPATH ở dạng Windows (C:\...) để Java đọc đúng,
            # thay vì lẫn lộn /c/Users/... (Unix-style từ pwd) với C:\... (từ Maven).
            local WIN_DIR WIN_CP BAT WIN_BAT p wp
            WIN_DIR="$(cygpath -w "$PROJECT_DIR" 2>/dev/null || pwd -W 2>/dev/null || pwd)"

            # Chuyển từng phần của CLASSPATH (đang dùng separator ';') sang Windows-style.
            # Dùng cygpath -w cho từng entry; nếu không có cygpath thì giữ nguyên.
            WIN_CP=""
            local _IFS_SAVED="$IFS"
            IFS=';'
            for p in $CLASSPATH; do
                [ -z "$p" ] && continue
                wp="$(cygpath -w "$p" 2>/dev/null || echo "$p")"
                WIN_CP="${WIN_CP:+$WIN_CP;}$wp"
            done
            IFS="$_IFS_SAVED"

            BAT="target/client-$i.bat"
            # Dùng CRLF cho .bat (Windows yêu cầu), sinh bằng printf để chắc ăn
            {
                printf '@echo off\r\n'
                printf 'title Client %s\r\n' "$i"
                printf 'cd /D "%s"\r\n' "$WIN_DIR"
                printf 'java -cp "%s" uet.cs2043_9.group17.client.Launcher\r\n' "$WIN_CP"
                # Chỉ pause khi java exit với mã lỗi — để xem traceback nếu crash
                printf 'if errorlevel 1 pause\r\n'
            } > "$BAT"

            WIN_BAT="$(cygpath -w "$PROJECT_DIR/$BAT" 2>/dev/null || echo "$BAT")"
            # start "" "<.bat>" — empty title là cần thiết vì start coi quoted string
            # đầu tiên là tiêu đề cửa sổ
            cmd.exe //c start "" "$WIN_BAT"
            ;;

        linux*)
            # Linux: thử các terminal phổ biến theo thứ tự ưu tiên
            local CMD="java -cp '$CLASSPATH' uet.cs2043_9.group17.client.Launcher; echo; read -p 'Press enter to close...'"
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
                    uet.cs2043_9.group17.client.Launcher > "target/client-$i.log" 2>&1 &)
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
