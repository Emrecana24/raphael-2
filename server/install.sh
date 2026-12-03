#!/usr/bin/env bash
set -e
SDIR="$(cd "$(dirname "$0")" && pwd)"
B="$HOME/.raphael-cs"
mkdir -p "$B/jobs" "$B/undo" "$B/tmp_pull"
cp "$SDIR/server.py" "$SDIR/csctl.sh" "$SDIR/gist_sync.py" "$B/"
chmod +x "$B/csctl.sh"
[ -x "$B/devtunnel" ] || { curl -fsSL -o "$B/devtunnel" https://aka.ms/TunnelsCliDownload/linux-x64 && chmod +x "$B/devtunnel"; } || true
[ -x "$B/cloudflared" ] || { curl -fsSL -o "$B/cloudflared" https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64 && chmod +x "$B/cloudflared"; } || true
DP="/usr/local/share/docker-init.sh"
if [ -f "$DP" ] && ! grep -q "raphael-cs" "$DP"; then
  python3 -c "p=\"/usr/local/share/docker-init.sh\";s=open(p).read();hk=\"if [ -x /home/codespace/.raphael-cs/csctl.sh ]; then\n  nohup bash /home/codespace/.raphael-cs/csctl.sh start >/tmp/rph-cs-start.log 2>&1 </dev/null &\nfi\n\";i=s.rfind(\"exec \\\"\\$@\\\"\");open(p,\"w\").write(s[:i]+hk+s[i:]) if i>=0 else None" 2>/dev/null || true
fi
bash "$B/csctl.sh" start
