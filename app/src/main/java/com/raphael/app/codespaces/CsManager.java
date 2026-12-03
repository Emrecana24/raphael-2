package com.raphael.app.codespaces;
import android.content.Context;
import android.os.*;
import java.io.File;
import java.util.*;
public class CsManager {
    public interface Host {
        void csAcquireWake();
        void csReleaseWake();
        boolean csIsGenerating();
        String csChatId();
        void csUpdateStatus();
        void csSendFollowup(String full, String shown, List<File> files);
        void csToast(String msg);
        void csAlert(String title, String msg);
        void csUiApproval(List<CsProtocol.Action> actions);
        void csUiExecDone(List<CsProtocol.ExecResult> res, boolean sentBack);
        void csUiChanged();
    }
    public interface DoneCb { void done(List<CsProtocol.ExecResult> res); }
    public interface VmCb { void onStep(String msg); void onDone(boolean ok, String msg); }
    private final Context ctx;
    private final Host host;
    private final Handler h = new Handler(Looper.getMainLooper());
    public final CsConfig cfg;
    public boolean mode = false, running = false, canUndo = false, panelOpen = false, vmBusy = false;
    public String curCwd = "/workspaces/raphael-2", pendingChatId = null, stage = "", vmStage = "", lastVmErr = "";
    public int autoTurns = 0;
    public List<CsProtocol.Action> pendingActions = null;
    private CsClient.Runner activeRunner = null;
    private int opSeq = 0, vmSeq = 0;
    public CsManager(Context c, Host h) { ctx = c.getApplicationContext(); host = h; cfg = new CsConfig(ctx); }
    public boolean isBgActive() { return mode || running || vmBusy; }
    public boolean isBarVisible() { return mode || running || vmBusy || panelOpen; }
    public void openBarOnly() { panelOpen = true; host.csUiChanged(); host.csUpdateStatus(); }
    public void closeBarOnly() { panelOpen = false; host.csUiChanged(); host.csUpdateStatus(); }
    public void reset() {
        opSeq++; vmSeq++; if (activeRunner != null) { activeRunner.cancel(); activeRunner = null; }
        mode = false; running = false; canUndo = false; panelOpen = false; vmBusy = false; autoTurns = 0; stage = ""; vmStage = ""; lastVmErr = "";
        pendingActions = null; pendingChatId = null; host.csUiChanged();
    }
    public void syncServerGist(final CsProfiles.Machine m) {
        final CsProfiles.Account acc = cfg.profiles.accountFor(m); if (acc == null || acc.pat.isEmpty() || m == null || m.token.isEmpty()) return;
        CsGhApi.ensureTunnelGist(acc.pat, acc.gistId, (ok, gid, msg) -> {
            if (!ok || gid.isEmpty()) return;
            if (!gid.equals(acc.gistId)) { acc.gistId = gid; cfg.profiles.saveAccount(acc); }
            CsGhApi.pushGistToServer(m.bestUrl(), m.token, gid, acc.pat);
        });
    }
    public void connectMachine(CsProfiles.Machine m, String liveUrl, String cfUrl, String task) {
        if (m == null) return;
        if (cfUrl != null && !cfUrl.isEmpty()) m.tunnelUrl = cfUrl; else if (liveUrl != null && !liveUrl.isEmpty() && !liveUrl.equals(m.url)) m.tunnelUrl = liveUrl;
        cfg.profiles.saveMachine(m); cfg.profiles.setActive(m.id); panelOpen = true; syncServerGist(m); activate(task);
    }
    public void startAndConnect(final CsProfiles.Machine m, final String task, final VmCb cb) {
        if (m == null || m.csName.isEmpty()) { if (cb != null) cb.onDone(false, "Codespace adi eksik"); return; }
        final CsProfiles.Account acc = cfg.profiles.accountFor(m); final String pat = acc == null ? "" : acc.pat;
        if (pat.isEmpty()) { if (cb != null) cb.onDone(false, "Bu makine icin GitHub PAT gerekli"); return; }
        if (m.url.isEmpty() && m.tunnelUrl.isEmpty()) m.url = CsProfiles.defUrl(m.csName);
        if (m.token.isEmpty()) { if (cb != null) cb.onDone(false, "Once makine icin Sunucu Tokeni kaydedin"); return; }
        final int seq = ++vmSeq; vmBusy = true; panelOpen = true; lastVmErr = ""; vmStage = "Codespace durumu kontrol ediliyor...";
        host.csAcquireWake(); host.csUiChanged(); host.csUpdateStatus(); if (cb != null) cb.onStep(vmStage);
        CsGhApi.ensureTunnelGist(pat, acc.gistId, (gok, gid, gmsg) -> {
            if (seq != vmSeq) return;
            if (gok && !gid.isEmpty() && !gid.equals(acc.gistId)) { acc.gistId = gid; cfg.profiles.saveAccount(acc); }
            final String useGid = gok ? gid : "";
            final String gistWarn = gok ? "" : " (Gist yok: " + gmsg + ")";
            CsGhApi.getCodespace(pat, m.csName, (ok, st, msg) -> {
                if (seq != vmSeq) return;
                if (ok && "Available".equalsIgnoreCase(st)) { vmStep(seq, "VM acik, sunucu/tunel kontrol ediliyor..." + gistWarn, cb); waitHealth(seq, acc, useGid, m, task, System.currentTimeMillis(), cb); return; }
                if (ok && ("Starting".equalsIgnoreCase(st) || "Queued".equalsIgnoreCase(st) || "Rebuilding".equalsIgnoreCase(st))) { vmStep(seq, "VM aciliyor (" + st + ")...", cb); waitVm(seq, acc, useGid, m, task, System.currentTimeMillis(), cb); return; }
                if (!m.tunnelUrl.contains("devtunnels.ms")) { m.tunnelUrl = ""; cfg.profiles.saveMachine(m); }
                vmStep(seq, "Codespace baslatiliyor...", cb);
                CsGhApi.startCodespace(pat, m.csName, (ok2, st2, msg2) -> {
                    if (seq != vmSeq) return;
                    if (!ok2) { vmEnd(seq, false, msg2, cb); return; }
                    vmStep(seq, "VM baslatildi (" + st2 + "), acilmasi bekleniyor...", cb);
                    waitVm(seq, acc, useGid, m, task, System.currentTimeMillis(), cb);
                });
            });
        });
    }
    private void vmStep(int seq, String s, VmCb cb) { if (seq != vmSeq) return; vmStage = s; host.csUpdateStatus(); if (cb != null) cb.onStep(s); }
    private void vmEnd(int seq, boolean ok, String msg, VmCb cb) {
        if (seq != vmSeq) return; vmBusy = false; vmStage = ""; if (!ok) lastVmErr = msg;
        if (!host.csIsGenerating() && !running) host.csReleaseWake();
        host.csUiChanged(); host.csUpdateStatus();
        if (cb != null) cb.onDone(ok, msg);
        if (!ok) host.csAlert("Codespaces Hatasi", msg);
    }
    private void waitVm(final int seq, final CsProfiles.Account acc, final String gid, final CsProfiles.Machine m, final String task, final long t0, final VmCb cb) {
        h.postDelayed(() -> {
            if (seq != vmSeq) return;
            long sec = (System.currentTimeMillis() - t0) / 1000;
            if (sec > 240) { vmEnd(seq, false, "VM acilma zaman asimi (240 sn)", cb); return; }
            CsGhApi.getCodespace(acc.pat, m.csName, (ok, st, msg) -> {
                if (seq != vmSeq) return;
                if (!ok) { vmStep(seq, "Durum tekrar soruluyor (" + msg + ") " + sec + " sn", cb); waitVm(seq, acc, gid, m, task, t0, cb); return; }
                if ("Available".equalsIgnoreCase(st)) { vmStep(seq, "VM acildi! Tunel/sunucu bekleniyor...", cb); waitHealth(seq, acc, gid, m, task, System.currentTimeMillis(), cb); return; }
                if ("Shutdown".equalsIgnoreCase(st) || "Stopped".equalsIgnoreCase(st)) { vmEnd(seq, false, "VM baslatilamadi (" + st + ")", cb); return; }
                vmStep(seq, "VM aciliyor (" + st + ")... " + sec + " sn", cb); waitVm(seq, acc, gid, m, task, t0, cb);
            });
        }, 3500);
    }
    private void waitHealth(final int seq, final CsProfiles.Account acc, final String gid, final CsProfiles.Machine m, final String task, final long t0, final VmCb cb) {
        if (seq != vmSeq) return;
        final long sec = (System.currentTimeMillis() - t0) / 1000;
        Runnable tryEndpoints = () -> {
            final String cand1 = !m.tunnelUrl.isEmpty() ? m.tunnelUrl : m.url;
            final String cand2 = (!m.tunnelUrl.isEmpty() && !m.url.isEmpty() && !m.url.equals(m.tunnelUrl)) ? m.url : "";
            CsGhApi.healthCheck(cand1, m.token, (ok, cwd, undo, cfUrl, msg) -> {
                if (seq != vmSeq) return;
                if (ok) { onHealthHit(seq, m, cand1, cfUrl, cwd, undo, task, cb); return; }
                if (!cand2.isEmpty()) {
                    CsGhApi.healthCheck(cand2, m.token, (ok2, cwd2, undo2, cf2, msg2) -> {
                        if (seq != vmSeq) return;
                        if (ok2) { onHealthHit(seq, m, cand2, cf2, cwd2, undo2, task, cb); return; }
                        afterHealthMiss(seq, acc, gid, m, task, t0, sec, msg, cb);
                    });
                } else afterHealthMiss(seq, acc, gid, m, task, t0, sec, msg, cb);
            });
        };
        if (!gid.isEmpty() && acc != null && !acc.pat.isEmpty()) {
            CsGhApi.readTunnelMap(acc.pat, gid, (mok, map, mmsg) -> {
                if (seq != vmSeq) return;
                CsGhApi.TunnelInfo ti = map.get(m.csName);
                long nowS = System.currentTimeMillis() / 1000;
                if (ti != null && !ti.url.isEmpty() && (nowS - ti.ts < 3600 || m.tunnelUrl.isEmpty())) {
                    if (!ti.url.equals(m.tunnelUrl)) { m.tunnelUrl = ti.url; cfg.profiles.saveMachine(m); }
                }
                tryEndpoints.run();
            });
        } else tryEndpoints.run();
    }
    private void onHealthHit(int seq, CsProfiles.Machine m, String liveUrl, String cfUrl, String cwd, int undo, String task, VmCb cb) {
        if (seq != vmSeq) return;
        vmBusy = false; vmStage = ""; if (!cwd.isEmpty()) curCwd = cwd; canUndo = undo > 0;
        if (cfUrl != null && !cfUrl.isEmpty()) m.tunnelUrl = cfUrl; else if (!liveUrl.equals(m.url)) m.tunnelUrl = liveUrl;
        cfg.profiles.saveMachine(m); cfg.profiles.setActive(m.id); syncServerGist(m);
        host.csUiChanged(); host.csUpdateStatus();
        if (cb != null) cb.onDone(true, "Baglandi: " + m.display());
        if (!host.csIsGenerating()) activate(task); else if (!running) host.csReleaseWake();
    }
    private void afterHealthMiss(int seq, CsProfiles.Account acc, String gid, CsProfiles.Machine m, String task, long t0, long sec, String msg, VmCb cb) {
        if (sec > 95) { vmEnd(seq, false, "VM acik ama sunucu/tunel yanit vermedi (" + msg + ")" + (gid.isEmpty() ? ". PAT gist izni gerekebilir." : ""), cb); return; }
        vmStep(seq, "Tunel/sunucu bekleniyor (" + msg + ")... " + sec + " sn", cb);
        h.postDelayed(() -> waitHealth(seq, acc, gid, m, task, t0, cb), 3500);
    }
    public void stopMachine(final CsProfiles.Machine m, final VmCb cb) {
        if (m == null || m.csName.isEmpty()) { if (cb != null) cb.onDone(false, "Codespace adi eksik"); return; }
        String pat = cfg.profiles.patFor(m); if (pat.isEmpty()) { if (cb != null) cb.onDone(false, "GitHub PAT gerekli"); return; }
        if (mode && m.id.equals(cfg.profiles.activeId())) deactivate(false, false);
        m.tunnelUrl = ""; cfg.profiles.saveMachine(m);
        final int seq = ++vmSeq; vmBusy = true; panelOpen = true; vmStage = "Codespace durduruluyor...";
        host.csUiChanged(); host.csUpdateStatus(); if (cb != null) cb.onStep(vmStage);
        CsGhApi.stopCodespace(pat, m.csName, (ok, st, msg) -> vmEnd(seq, ok, ok ? "Codespace durduruluyor (" + st + ")" : msg, cb));
    }
    public void cancelVmOp() { vmSeq++; vmBusy = false; vmStage = ""; if (!host.csIsGenerating() && !running) host.csReleaseWake(); host.csUiChanged(); host.csUpdateStatus(); }
    public void activate(String task) {
        mode = true; panelOpen = true; autoTurns = 0; pendingActions = null; pendingChatId = null;
        host.csUiChanged(); host.csUpdateStatus();
        String full = CsProtocol.buildAttachPrompt(ctx, curCwd, cfg.isAuto(), cfg.isUnlimited(), task);
        String shown = "\ud83d\udd0c /codespaces aktif \u00b7 codespaces_mcp.md" + (task == null || task.trim().isEmpty() ? "" : "\n" + task.trim());
        host.csSendFollowup(full, shown, null);
    }
    public void deactivate(boolean notify, boolean hasMsgs) {
        opSeq++; if (activeRunner != null) { activeRunner.cancel(); activeRunner = null; }
        mode = false; running = false; canUndo = false; panelOpen = false; autoTurns = 0; stage = "";
        pendingActions = null; pendingChatId = null; host.csUiChanged(); host.csUpdateStatus();
        if (notify && hasMsgs && !host.csIsGenerating()) host.csSendFollowup("[Sistem Bilgisi]: /codespaces MCP baglantisi kapatildi. Artik cs-mcp komut bloklari yazma; normal sohbete devam et.", "\ud83d\udd0c /codespaces kapatildi", null);
        else if (notify) host.csToast("Codespaces modu kapatildi");
    }
    public boolean handleAiReply(String md, Runnable uiDone) {
        if (!mode) return false;
        List<CsProtocol.Action> acts = CsProtocol.parseActions(md);
        if (acts.isEmpty()) { autoTurns = 0; return false; }
        boolean hasMut = CsProtocol.hasMutating(acts);
        if (!hasMut || (cfg.isAuto() && (cfg.isUnlimited() || autoTurns < 8))) { uiDone.run(); execute(acts, true, hasMut, null); return true; }
        autoTurns = 0; pendingChatId = host.csChatId(); pendingActions = acts; uiDone.run(); host.csUiApproval(acts); host.csUpdateStatus(); return true;
    }
    public void execute(List<CsProtocol.Action> acts, final boolean sendBack, final boolean countTurn, final DoneCb cb) {
        if (running) { host.csToast("Codespaces komutu zaten calisiyor"); return; }
        final String tc = host.csChatId(); final int seq = ++opSeq;
        pendingActions = null; pendingChatId = null; running = true; stage = "Codespaces calisiyor\u2026";
        host.csAcquireWake(); host.csUiChanged(); host.csUpdateStatus();
        final CsClient.Runner r = new CsClient.Runner(CsConfig.localRoot(ctx), cfg); activeRunner = r;
        r.run(acts, new CsClient.ExecCb() {
            @Override public void onProgress(int sec, String lbl) { if (seq == opSeq && activeRunner == r && (sec == 0 || sec % 2 == 0)) { stage = sec > 0 ? "Codespaces (" + sec + " sn): " + lbl : "Codespaces: " + lbl; host.csUpdateStatus(); } }
            @Override public void onDone(List<CsProtocol.ExecResult> res) {
                if (seq != opSeq) return;
                running = false; activeRunner = null; stage = "";
                List<File> attachFiles = new ArrayList<>();
                for (CsProtocol.ExecResult er : res) { if (er.cwd != null && !er.cwd.isEmpty()) curCwd = er.cwd; if (er.undoCount >= 0) canUndo = er.undoCount > 0; if (er.ok && er.action.op == CsProtocol.Op.ATTACH && !er.files.isEmpty()) attachFiles.addAll(er.files); }
                host.csUiChanged();
                if (cb != null) cb.done(res); else host.csUiExecDone(res, sendBack);
                int ok = 0; for (CsProtocol.ExecResult er : res) if (er.ok) ok++;
                if (sendBack && mode && !host.csIsGenerating() && tc.equals(host.csChatId())) {
                    if (countTurn) autoTurns++; else autoTurns = 0;
                    host.csSendFollowup(CsProtocol.formatFeedback(res), "\ud83d\udda5\ufe0f " + ok + "/" + res.size() + " islem -> modele iletildi", attachFiles);
                } else { if (!host.csIsGenerating()) host.csReleaseWake(); host.csUpdateStatus(); }
            }
        });
    }
    public void runUndo() { if (running) { host.csToast("Komut calisirken geri alinamaz"); return; } CsClient.fsUndo(cfg, (ok, msg, cwd, undo) -> { if (cwd != null && !cwd.isEmpty()) curCwd = cwd; if (undo >= 0) canUndo = undo > 0; host.csUiChanged(); host.csUpdateStatus(); host.csToast(msg); }); }
    public void stopRunning() { if (!running || activeRunner == null) return; stage = "Durduruluyor\u2026"; host.csUpdateStatus(); activeRunner.cancel(); }
    public void clearPending() { pendingActions = null; pendingChatId = null; host.csUpdateStatus(); }
}
