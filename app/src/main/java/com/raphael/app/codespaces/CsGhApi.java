package com.raphael.app.codespaces;
import android.os.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
public class CsGhApi {
    public static final int ST_UNKNOWN = 0, ST_OFF = 1, ST_VM_UP = 2, ST_READY = 3, ST_CLOSING = 4;
    public static class RemoteCs { public String name="", displayName="", state="", repo="", machineDesc="", webUrl="", accountId="", accountLogin=""; }
    public static class MachineStatus { public int st = ST_UNKNOWN; public String vmState="", detail="", cwd="", liveUrl="", cfUrl=""; public int undo = 0; }
    public static class TunnelInfo { public String url=""; public long ts=0; }
    public interface PatCb { void done(boolean ok, String login, String scopes, String msg); }
    public interface ListCb { void done(boolean ok, List<RemoteCs> list, String msg); }
    public interface StateCb { void done(boolean ok, String state, String msg); }
    public interface StatusCb { void done(MachineStatus s); }
    public interface HealthCb { void done(boolean ok, String cwd, int undo, String cfUrl, String msg); }
    public interface GistCb { void done(boolean ok, String gistId, String msg); }
    public interface MapCb { void done(boolean ok, Map<String, TunnelInfo> map, String msg); }
    private static class GhRes { int code; String body="", scopes=""; JSONObject obj; }
    private static GhRes ghReqRaw(String pat, String m, String p, JSONObject b, int ms) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com" + p).openConnection();
        c.setInstanceFollowRedirects(false); c.setConnectTimeout(10000); c.setReadTimeout(ms);
        c.setRequestMethod(m); c.setRequestProperty("Authorization", "Bearer " + pat.trim());
        c.setRequestProperty("Accept", "application/vnd.github+json"); c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        c.setRequestProperty("User-Agent", "Raphael-Android");
        if (b != null) { c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json; charset=utf-8"); try (OutputStream o = c.getOutputStream()) { o.write(b.toString().getBytes("UTF-8")); } }
        else if ("POST".equals(m)) { c.setDoOutput(true); c.setFixedLengthStreamingMode(0); }
        GhRes res = new GhRes(); res.code = c.getResponseCode();
        String sc = c.getHeaderField("X-OAuth-Scopes"); res.scopes = sc == null ? "" : sc;
        InputStream in = res.code < 400 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        if (in != null) { byte[] bf = new byte[8192]; int n; while ((n = in.read(bf)) > 0) bo.write(bf, 0, n); in.close(); }
        c.disconnect(); res.body = bo.toString("UTF-8").trim();
        res.obj = res.body.startsWith("{") ? new JSONObject(res.body) : new JSONObject(); return res;
    }
    private static String ghErr(int c, JSONObject r, Exception e) {
        if (e != null) return "Ag: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        if (c == 401) return "PAT gecersiz (401)";
        if (c == 403) return "PAT yetkisi yetersiz (403)";
        if (c == 404) return "Bulunamadi (404)";
        String m = r != null ? r.optString("message", "") : "";
        return m.isEmpty() ? "HTTP " + c : m + " (" + c + ")";
    }
    public static void testPat(final String pat, final PatCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        if (pat == null || pat.trim().isEmpty()) { cb.done(false, "", "", "PAT bos"); return; }
        new Thread(() -> {
            try {
                GhRes r = ghReqRaw(pat, "GET", "/user", null, 12000); boolean ok = r.code == 200;
                String lg = r.obj.optString("login", ""), sc = r.scopes.isEmpty() ? (pat.trim().startsWith("github_pat_") ? "fine-grained" : "") : r.scopes;
                h.post(() -> cb.done(ok, lg, sc, ok ? "Bagli: @" + lg : ghErr(r.code, r.obj, null)));
            } catch (Exception e) { h.post(() -> cb.done(false, "", "", ghErr(0, null, e))); }
        }).start();
    }
    public static void listCodespaces(final String pat, final String accId, final String accLogin, final ListCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        if (pat == null || pat.trim().isEmpty()) { cb.done(false, Collections.emptyList(), "PAT bos"); return; }
        new Thread(() -> {
            try {
                GhRes r = ghReqRaw(pat, "GET", "/user/codespaces?per_page=50", null, 12000);
                if (r.code != 200) { h.post(() -> cb.done(false, Collections.emptyList(), ghErr(r.code, r.obj, null))); return; }
                JSONArray arr = r.obj.optJSONArray("codespaces"); List<RemoteCs> out = new ArrayList<>();
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i); RemoteCs cs = new RemoteCs();
                    cs.name = o.optString("name", ""); cs.displayName = o.optString("display_name", ""); cs.state = o.optString("state", "");
                    JSONObject rp = o.optJSONObject("repository"); cs.repo = rp != null ? rp.optString("full_name", "") : "";
                    JSONObject mc = o.optJSONObject("machine"); cs.machineDesc = mc != null ? mc.optString("display_name", "") : "";
                    cs.webUrl = o.optString("web_url", ""); cs.accountId = accId == null ? "" : accId; cs.accountLogin = accLogin == null ? "" : accLogin;
                    if (!cs.name.isEmpty()) out.add(cs);
                }
                h.post(() -> cb.done(true, out, "OK"));
            } catch (Exception e) { h.post(() -> cb.done(false, Collections.emptyList(), ghErr(0, null, e))); }
        }).start();
    }
    public static void getCodespace(final String pat, final String csName, final StateCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try { GhRes r = ghReqRaw(pat, "GET", "/user/codespaces/" + URLEncoder.encode(csName, "UTF-8"), null, 10000); boolean ok = r.code == 200; h.post(() -> cb.done(ok, r.obj.optString("state", ""), ok ? "OK" : ghErr(r.code, r.obj, null))); }
            catch (Exception e) { h.post(() -> cb.done(false, "", ghErr(0, null, e))); }
        }).start();
    }
    public static void startCodespace(final String pat, final String csName, final StateCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try { GhRes r = ghReqRaw(pat, "POST", "/user/codespaces/" + URLEncoder.encode(csName, "UTF-8") + "/start", null, 20000); boolean ok = r.code == 200 || r.code == 202; h.post(() -> cb.done(ok, r.obj.optString("state", "Starting"), ok ? "Baslatildi" : ghErr(r.code, r.obj, null))); }
            catch (Exception e) { h.post(() -> cb.done(false, "", ghErr(0, null, e))); }
        }).start();
    }
    public static void stopCodespace(final String pat, final String csName, final StateCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try { GhRes r = ghReqRaw(pat, "POST", "/user/codespaces/" + URLEncoder.encode(csName, "UTF-8") + "/stop", null, 20000); boolean ok = r.code == 200 || r.code == 202; h.post(() -> cb.done(ok, r.obj.optString("state", "ShuttingDown"), ok ? "Durduruldu" : ghErr(r.code, r.obj, null))); }
            catch (Exception e) { h.post(() -> cb.done(false, "", ghErr(0, null, e))); }
        }).start();
    }
    private static String ensureGistSync(String pat, String cachedId, String[] errOut) throws Exception {
        if (cachedId != null && !cachedId.isEmpty()) {
            GhRes r = ghReqRaw(pat, "GET", "/gists/" + cachedId, null, 10000);
            if (r.code == 200 && r.obj.optJSONObject("files") != null) return cachedId;
        }
        GhRes ls = ghReqRaw(pat, "GET", "/gists?per_page=30", null, 12000);
        if (ls.code == 200 && ls.body.startsWith("[")) {
            JSONArray arr = new JSONArray(ls.body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if ("raphael-cs-tunnels".equals(o.optString("description"))) return o.optString("id", "");
            }
        }
        JSONObject body = new JSONObject().put("description", "raphael-cs-tunnels").put("public", false)
            .put("files", new JSONObject().put("tunnels.json", new JSONObject().put("content", "{}")));
        GhRes cr = ghReqRaw(pat, "POST", "/gists", body, 12000);
        if (cr.code == 201 || cr.code == 200) return cr.obj.optString("id", "");
        errOut[0] = cr.code == 403 || cr.code == 404 ? "PAT gist izni eksik (Tokens > gist secin)" : ghErr(cr.code, cr.obj, null);
        return "";
    }
    public static void ensureTunnelGist(final String pat, final String cachedId, final GistCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try { String[] err = {""}; String gid = ensureGistSync(pat, cachedId, err); h.post(() -> cb.done(!gid.isEmpty(), gid, gid.isEmpty() ? err[0] : "OK")); }
            catch (Exception e) { h.post(() -> cb.done(false, "", ghErr(0, null, e))); }
        }).start();
    }
    private static Map<String, TunnelInfo> readGistMapSync(String pat, String gid) {
        Map<String, TunnelInfo> out = new HashMap<>();
        try {
            GhRes r = ghReqRaw(pat, "GET", "/gists/" + gid, null, 10000); if (r.code != 200) return out;
            JSONObject fs = r.obj.optJSONObject("files"); if (fs == null) return out;
            JSONObject tf = fs.optJSONObject("tunnels.json"); if (tf == null) return out;
            JSONObject mp = new JSONObject(tf.optString("content", "{}"));
            Iterator<String> ks = mp.keys(); while (ks.hasNext()) { String k = ks.next(); JSONObject v = mp.optJSONObject(k); if (v != null) { TunnelInfo ti = new TunnelInfo(); ti.url = CsConfig.normUrl(v.optString("url", "")); ti.ts = v.optLong("ts", 0); if (!ti.url.isEmpty()) out.put(k, ti); } }
        } catch (Exception ignored) {} return out;
    }
    public static void readTunnelMap(final String pat, final String gistId, final MapCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        if (pat == null || pat.isEmpty() || gistId == null || gistId.isEmpty()) { cb.done(false, Collections.emptyMap(), "Bos"); return; }
        new Thread(() -> { Map<String, TunnelInfo> m = readGistMapSync(pat, gistId); h.post(() -> cb.done(true, m, "OK")); }).start();
    }
    public static void pushGistToServer(final String baseUrl, final String token, final String gistId, final String pat) {
        if (baseUrl.isEmpty() || token.isEmpty() || gistId.isEmpty() || pat.isEmpty()) return;
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(CsConfig.normUrl(baseUrl) + "/cs/set_gist").openConnection();
                c.setInstanceFollowRedirects(false); c.setConnectTimeout(6000); c.setReadTimeout(8000);
                c.setRequestMethod("POST"); c.setRequestProperty("Authorization", "Bearer " + token.trim()); c.setRequestProperty("X-Raphael-Auth", "Bearer " + token.trim()); c.setRequestProperty("X-Tunnel-Skip-AntiPhishing-Page", "true");
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8"); c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream()) { o.write(new JSONObject().put("gist_id", gistId).put("pat", pat).toString().getBytes("UTF-8")); }
                c.getResponseCode(); c.disconnect();
            } catch (Exception ignored) {}
        }).start();
    }
    private static MachineStatus healthSync(String u, String tk) {
        MachineStatus ms = new MachineStatus();
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(CsConfig.normUrl(u) + "/health").openConnection();
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(5000); c.setReadTimeout(7000);
            c.setRequestMethod("GET"); c.setRequestProperty("Authorization", "Bearer " + tk.trim()); c.setRequestProperty("X-Raphael-Auth", "Bearer " + tk.trim()); c.setRequestProperty("X-Tunnel-Skip-AntiPhishing-Page", "true"); c.setRequestProperty("Accept", "application/json");
            int code = c.getResponseCode(); InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (in != null) { byte[] bf = new byte[4096]; int n; while ((n = in.read(bf)) > 0) bo.write(bf, 0, n); in.close(); }
            c.disconnect(); String s = bo.toString("UTF-8").trim();
            if (code == 200 && s.startsWith("{")) { JSONObject o = new JSONObject(s); if (o.optBoolean("ok")) { ms.st = ST_READY; ms.cwd = o.optString("cwd", ""); ms.undo = o.optInt("undo", 0); ms.cfUrl = CsConfig.normUrl(o.optString("cf_url", "")); ms.liveUrl = CsConfig.normUrl(u); ms.detail = ms.cwd.isEmpty() ? "Bagli" : ms.cwd; return ms; } }
            ms.st = ST_OFF; ms.detail = (code == 301 || code == 302) ? "Port private" : (code == 401 || code == 403) ? "Token hatali" : code == 404 ? "Sunucu/tunel kapali" : "HTTP " + code;
        } catch (Exception e) { ms.st = ST_OFF; ms.detail = e.getMessage() == null ? "Erisilemiyor" : e.getMessage(); }
        return ms;
    }
    public static void healthCheck(final String u, final String tk, final HealthCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> { MachineStatus r = healthSync(u, tk); h.post(() -> cb.done(r.st == ST_READY, r.cwd, r.undo, r.cfUrl, r.detail)); }).start();
    }
    public static void probeMachine(final CsProfiles.Machine m, final String vmKnown, final String gistUrl, final String pat, final StatusCb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String vm = vmKnown == null ? "" : vmKnown;
            if (vm.isEmpty() && pat != null && !pat.isEmpty() && !m.csName.isEmpty()) {
                try { GhRes r = ghReqRaw(pat, "GET", "/user/codespaces/" + URLEncoder.encode(m.csName, "UTF-8"), null, 8000); if (r.code == 200) vm = r.obj.optString("state", ""); } catch (Exception ignored) {}
            }
            MachineStatus ms;
            if (vm.equalsIgnoreCase("Shutdown") || vm.equalsIgnoreCase("Stopped")) { ms = new MachineStatus(); ms.st = ST_OFF; ms.vmState = vm; ms.detail = "Kapali (" + vm + ")"; }
            else if (vm.equalsIgnoreCase("ShuttingDown") || vm.equalsIgnoreCase("Stopping")) { ms = new MachineStatus(); ms.st = ST_CLOSING; ms.vmState = vm; ms.detail = "Kapaniyor (" + vm + ")..."; }
            else if (vm.equalsIgnoreCase("Starting") || vm.equalsIgnoreCase("Rebuilding") || vm.equalsIgnoreCase("Queued")) { ms = new MachineStatus(); ms.st = ST_VM_UP; ms.vmState = vm; ms.detail = vm; }
            else if (!m.token.isEmpty() && (!(gistUrl == null || gistUrl.isEmpty()) || !m.tunnelUrl.isEmpty() || !m.url.isEmpty())) {
                List<String> cands = new ArrayList<>();
                if (gistUrl != null && !gistUrl.isEmpty()) cands.add(CsConfig.normUrl(gistUrl));
                if (!m.tunnelUrl.isEmpty() && !cands.contains(m.tunnelUrl)) cands.add(m.tunnelUrl);
                if (!m.url.isEmpty() && !cands.contains(m.url)) cands.add(m.url);
                ms = null; for (String cu : cands) { MachineStatus t = healthSync(cu, m.token); if (t.st == ST_READY) { ms = t; break; } if (ms == null) ms = t; }
                if (ms == null) ms = new MachineStatus();
                ms.vmState = vm;
                if (ms.st != ST_READY && "Available".equalsIgnoreCase(vm)) { ms.st = ST_VM_UP; ms.detail = "VM acik · " + ms.detail; }
            } else { ms = new MachineStatus(); ms.vmState = vm; ms.st = "Available".equalsIgnoreCase(vm) ? ST_VM_UP : ST_UNKNOWN; ms.detail = ms.st == ST_VM_UP ? "VM acik · Token eksik" : "URL/Token eksik"; }
            final MachineStatus fms = ms; h.post(() -> cb.done(fms));
        }).start();
    }
}
