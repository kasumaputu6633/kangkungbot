#!/bin/bash

LAVALINK_VERSION="4.2.2"
JAR="Lavalink.jar"

if [ ! -f "$JAR" ]; then
    echo "Downloading Lavalink $LAVALINK_VERSION..."
    curl -L -o "$JAR" "https://github.com/lavalink-devs/Lavalink/releases/download/$LAVALINK_VERSION/Lavalink.jar"
    echo "Download selesai."
fi

java -jar "$JAR"
