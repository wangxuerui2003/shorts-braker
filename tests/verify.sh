#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=app/src/main/java/local/oneclip
javac --release 17 -Xlint:all -Werror -d "$out" \
    "$src/DragRule.java" "$src/TouchTrace.java" "$src/Platforms.java" \
    "$src/FeedSession.java" "$src/PlayerWindow.java" tests/*Test.java
for file in tests/*Test.java; do
    java -cp "$out" "local.oneclip.$(basename "$file" .java)"
done
