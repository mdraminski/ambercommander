#!/bin/sh
set -eu

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    java="$JAVA_HOME/bin/java"
else
    java=java
fi

launcher=$0
while [ -L "$launcher" ]; do
    target=$(readlink "$launcher")
    case $target in
        /*) launcher=$target ;;
        *) launcher=$(dirname "$launcher")/$target ;;
    esac
done

# Keep relative paths for the shipped modules, configuration and optional dependencies.
cd -- "$(dirname "$launcher")"
exec "$java" --class-path 'mods/lib/*' @JAVA_OPTIONS@ \
    --module-path mods --module org.mucommander/com.mucommander.main.muCommander "$@"
