#!/usr/bin/env bash
set -e
SDIR="$(cd "$(dirname "$0")" && pwd)"
B="$HOME/.raphael-cs"
RAW="${RPH_SERVER_RAW:-https://raw.githubusercontent.com/Emrecana24/raphael-2/main/server}"
mkdir -p "$B/jobs" "$B/undo" "$B/tmp_pull"
for fn in server.py csctl.sh gist_sync.py; do
  if [ -f "$SDIR/$fn" ]; then cp "$SDIR/$fn" "$B/$fn"
  else curl -fsSL "$RAW/$fn" -o "$B/$fn"; fi
done
chmod +x "$B/csctl.sh"
python3 - <<'PY'
import os, json, hashlib
B = os.path.expanduser("~/.raphael-cs")
def get_cs():
    v = os.environ.get("CODESPACE_NAME", "").strip()
    if v: return v
    try:
        md = json.load(open("/workspaces/.codespaces/shared/merged_devcontainer.json", encoding="utf-8"))
        return str((md.get("remoteEnv") or {}).get("CODESPACE_NAME") or "").strip()
    except Exception: return ""
def get_boot():
    raw = os.environ.get("RPH_CS_BOOT", "").strip()
    if not raw:
        p = "/workspaces/.codespaces/shared/user-secrets-envs.json"
        if os.path.isfile(p):
            try: raw = str(json.load(open(p, encoding="utf-8")).get("RPH_CS_BOOT") or "").strip()
            except Exception: pass
    if not raw: return {}
    try: return json.loads(raw)
    except Exception: return {}
boot = get_boot()
cs = get_cs()
seed = str(boot.get("seed") or "").strip()
gid = str(boot.get("gist_id") or "").strip()
pat = str(boot.get("pat") or "").strip()
kf = os.path.join(B, "secret.key")
if seed and cs and not os.path.isfile(kf):
    tok = hashlib.sha256((seed + ":" + cs).encode("utf-8")).hexdigest()[:32]
    open(kf, "w", encoding="utf-8").write(tok)
    os.chmod(kf, 0o600)
gf = os.path.join(B, "gist.json")
if gid and pat and not os.path.isfile(gf):
    open(gf, "w", encoding="utf-8").write(json.dumps({"gist_id": gid, "pat": pat, "cs": cs}))
    os.chmod(gf, 0o600)
PY
[ -x "$B/cloudflared" ] || { curl -fsSL --retry 2 -o "$B/cloudflared" https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64 && chmod +x "$B/cloudflared"; } || true
DP="/usr/local/share/docker-init.sh"
if [ -f "$DP" ] && ! grep -q "raphael-cs" "$DP"; then
  HOOK='for _u in "$HOME" /home/codespace /home/vscode; do\n  if [ -x "$_u/.raphael-cs/csctl.sh" ]; then\n    _ow=$(stat -c "%U" "$_u/.raphael-cs" 2>/dev/null || echo "")\n    if [ "$(id -u)" = "0" ] && [ -n "$_ow" ] && [ "$_ow" != "root" ] && id "$_ow" >/dev/null 2>&1; then\n      su -s /bin/bash "$_ow" -c "HOME=$_u nohup bash $_u/.raphael-cs/csctl.sh start >/tmp/rph-cs-start.log 2>&1 </dev/null &" >/dev/null 2>&1 || true\n    else\n      HOME="$_u" nohup bash "$_u/.raphael-cs/csctl.sh" start >/tmp/rph-cs-start.log 2>&1 </dev/null &\n    fi\n    break\n  fi\ndone\n'
  if [ -w "$DP" ]; then
    python3 -c "import sys;p=sys.argv[1];hk=sys.argv[2];s=open(p).read();i=s.rfind('exec \"\$@\"');open(p,'w').write(s[:i]+hk.replace('\\\\n','\n')+s[i:]) if i>=0 else None" "$DP" "$HOOK" 2>/dev/null || true
  elif command -v sudo >/dev/null 2>&1; then
    sudo -n python3 -c "import sys;p=sys.argv[1];hk=sys.argv[2];s=open(p).read();i=s.rfind('exec \"\$@\"');open(p,'w').write(s[:i]+hk.replace('\\\\n','\n')+s[i:]) if i>=0 else None" "$DP" "$HOOK" 2>/dev/null || true
  fi
fi
bash "$B/csctl.sh" start
if [ ! -x "$B/devtunnel" ]; then
  nohup bash -c "curl -fsSL -o \"$B/devtunnel\" https://aka.ms/TunnelsCliDownload/linux-x64 && chmod +x \"$B/devtunnel\"" >/dev/null 2>&1 </dev/null &
fi
