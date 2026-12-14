#!/usr/bin/env bash

echo "detecting os..."
detected_os="win"
if [[ "$OSTYPE" == "linux-gnu" ]]; then
  detected_os="linux"
elif [[ "$OSTYPE" == "darwin"* ]]; then
  detected_os="macos"
fi
echo "detected os: $detected_os"

echo "detecting architecture..."
detected_arch=""
if [[ "$OSTYPE" == "darwin"* ]]; then
  detected_arch=$(uname -m)
elif [[ "$OSTYPE" == "linux-gnu"* ]]; then
  detected_arch=$(uname -m)
fi
echo "detected architecture: $detected_arch"

base_dir=$(pwd)
parent_dir=$base_dir/../
exec_dir="youtube-dl-exec"

downloadable_file=""
if [[ "$detected_os" == "macos" ]]; then
  downloadable_file="yt-dlp_macos"
elif [[ "$detected_os" == "linux" ]]; then
  if [[ "$detected_arch" == "aarch64" ]]; then
    downloadable_file="yt-dlp_linux_aarch64"
  else
    downloadable_file="yt-dlp_linux"
  fi
fi
url="https://github.com/yt-dlp/yt-dlp/releases/latest/download/$downloadable_file"
echo "downloading from $downloadable_file..."

mkdir -p "$parent_dir"/$exec_dir/
cd $parent_dir/$exec_dir/
echo "Entered "$(pwd)
curl -L $url -o youtube-dl
chmod a+x youtube-dl
./youtube-dl --help