#!/data/data/com.termux/files/usr/bin/bash
set -eu
mkdir -p "$HOME/.termux" "$PREFIX/var/axai-share"
touch "$HOME/.termux/termux.properties"
sed -i '/^allow-external-apps[[:space:]]*=/d' "$HOME/.termux/termux.properties"
echo 'allow-external-apps = true' >> "$HOME/.termux/termux.properties"
if [ ! -e "$PREFIX/bin/axai-share-handler" ]; then
cat > "$PREFIX/bin/axai-share-handler" <<'HANDLER'
#!/data/data/com.termux/files/usr/bin/bash
set -eu
mkdir -p "$PREFIX/var/axai-share"
for url in "$@"; do
 case "$url" in http://*|https://*) printf '%s\n' "$url" >> "$PREFIX/var/axai-share/urls.txt";; esac
done
HANDLER
chmod 700 "$PREFIX/bin/axai-share-handler"
fi
termux-reload-settings
