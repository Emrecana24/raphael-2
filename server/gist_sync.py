import os, json, time, urllib.request
B = os.path.expanduser("~/.raphael-cs")
gf = os.path.join(B, "gist.json")
uf = os.path.join(B, "cf.url")
def get_cs():
    v = os.environ.get("CODESPACE_NAME", "").strip()
    if v: return v
    try:
        md = json.load(open("/workspaces/.codespaces/shared/merged_devcontainer.json", encoding="utf-8"))
        return str((md.get("remoteEnv") or {}).get("CODESPACE_NAME") or "").strip()
    except Exception: return ""
if not os.path.isfile(gf) or not os.path.isfile(uf): raise SystemExit(0)
cfg = json.load(open(gf, encoding="utf-8"))
url = open(uf, encoding="utf-8").read().strip()
gid = cfg.get("gist_id", "").strip()
pat = cfg.get("pat", "").strip()
cs = (cfg.get("cs") or get_cs() or "default").strip()
if not gid or not pat or not url: raise SystemExit(0)
hdr = {"Authorization": "Bearer " + pat, "Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "Raphael-CS"}
req = urllib.request.Request("https://api.github.com/gists/" + gid, headers=hdr)
data = json.loads(urllib.request.urlopen(req, timeout=15).read().decode("utf-8"))
raw = ((data.get("files") or {}).get("tunnels.json") or {}).get("content") or "{}"
try: mp = json.loads(raw)
except Exception: mp = {}
mp[cs] = {"url": url, "ts": int(time.time())}
body = json.dumps({"files": {"tunnels.json": {"content": json.dumps(mp, ensure_ascii=False, indent=2)}}}).encode("utf-8")
hdr["Content-Type"] = "application/json"
preq = urllib.request.Request("https://api.github.com/gists/" + gid, data=body, headers=hdr, method="PATCH")
urllib.request.urlopen(preq, timeout=15).read()
print("GIST_SYNC_OK")
