package com.raphael.app.codespaces;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import com.raphael.app.code.CodeUi;
import com.raphael.app.ui.Ui;
import java.util.*;
public class CsMachinesUi {
    private static LinearLayout.LayoutParams lpTop(int dp) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = Ui.dp(dp); return l; }
    private static EditText inp(Context c, String hint, String val, boolean multi) {
        EditText e = new EditText(c); e.setHint(hint); e.setText(val); e.setTextSize(Ui.sp(12.5f)); e.setTextColor(Ui.TEXT); e.setHintTextColor(Ui.MUTED);
        e.setBackground(Ui.round(Ui.SURFACE, 10, Ui.BORDER, 1)); e.setPadding(Ui.dp(10), Ui.dp(8), Ui.dp(10), Ui.dp(8));
        if (multi) e.setMaxLines(3); else e.setSingleLine(true); return e;
    }
    private static int colorFor(int st) { return st == CsGhApi.ST_READY ? Ui.GREEN : st == CsGhApi.ST_VM_UP ? Ui.AMBER : (st == CsGhApi.ST_OFF || st == CsGhApi.ST_CLOSING) ? Ui.RED : Ui.MUTED; }
    public static void showMachinesDialog(final Context c, final CsManager mgr, final String pendingTask, final Runnable onSync) {
        LinearLayout box = CodeUi.dialogBox(c); final Dialog d = CodeUi.themedDialog(c, box);
        LinearLayout hdr = new LinearLayout(c); hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tt = Ui.text(c, "Codespaces Makineleri", 16.5f, Ui.TEXT); tt.setTypeface(Typeface.SERIF, Typeface.BOLD);
        hdr.addView(tt, new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView refBtn = Ui.pill(c, "Yenile", 11, Ui.TEXT, Ui.BUBBLE, Ui.BORDER);
        hdr.addView(refBtn, new LinearLayout.LayoutParams(-2, -2)); box.addView(hdr);
        final TextView subTv = Ui.text(c, "Kontrol ediliyor...", 11.5f, Ui.MUTED); box.addView(subTv, lpTop(6));
        ScrollView sv = CodeUi.maxScroll(c, 280); final LinearLayout list = new LinearLayout(c); list.setOrientation(LinearLayout.VERTICAL); sv.addView(list, new ViewGroup.LayoutParams(-1, -2));
        box.addView(sv, lpTop(10));
        final Handler h = new Handler(Looper.getMainLooper());
        final int[] gen = {0}; final boolean[] alive = {true};
        final Runnable[] refresh = new Runnable[1];
        final Runnable autoRef = () -> { if (alive[0] && d.isShowing() && refresh[0] != null) refresh[0].run(); };
        d.setOnDismissListener(di -> { alive[0] = false; h.removeCallbacks(autoRef); });
        refresh[0] = () -> {
            h.removeCallbacks(autoRef); final int g = ++gen[0]; list.removeAllViews();
            final List<CsProfiles.Account> accs = mgr.cfg.profiles.accounts();
            final List<CsProfiles.Machine> macs = mgr.cfg.profiles.machines();
            subTv.setText(accs.size() + " PAT · " + macs.size() + " makine · test ediliyor...");
            final Map<String, CsGhApi.RemoteCs> remoteMap = new LinkedHashMap<>();
            final Map<String, String> gistUrls = new HashMap<>();
            final int[] remAcc = {accs.size()};
            Runnable afterAcc = () -> {
                if (!alive[0] || g != gen[0]) return;
                list.removeAllViews(); Set<String> shownCs = new HashSet<>(); boolean hasTrans = false;
                for (final CsProfiles.Machine m : macs) {
                    CsGhApi.RemoteCs rc = !m.csName.isEmpty() ? remoteMap.get(m.csName) : null;
                    if (rc != null) shownCs.add(m.csName);
                    final String knownVm = rc != null ? rc.state : "";
                    if ("ShuttingDown".equalsIgnoreCase(knownVm) || "Stopping".equalsIgnoreCase(knownVm) || "Starting".equalsIgnoreCase(knownVm)) hasTrans = true;
                    if (rc != null && m.repo.isEmpty() && !rc.repo.isEmpty()) m.repo = rc.repo;
                    addMachineRow(c, d, mgr, m, knownVm, gistUrls.get(m.csName), pendingTask, refresh[0], onSync, list, g, gen, alive);
                }
                for (final CsGhApi.RemoteCs rc : remoteMap.values()) {
                    if (!shownCs.contains(rc.name)) {
                        if ("ShuttingDown".equalsIgnoreCase(rc.state) || "Stopping".equalsIgnoreCase(rc.state) || "Starting".equalsIgnoreCase(rc.state)) hasTrans = true;
                        addUnregisteredRow(c, d, mgr, rc, refresh[0], list);
                    }
                }
                if (macs.isEmpty() && remoteMap.isEmpty()) {
                    list.addView(Ui.text(c, "Kayitli makine veya PAT bulunamadi. Asagidan makine veya GitHub PAT ekleyin.", 12, Ui.MUTED));
                    subTv.setText("Baslamak icin PAT veya makine ekleyin");
                } else subTv.setText(accs.size() + " PAT · Secip onaylamak icin makineye dokun");
                if (hasTrans) h.postDelayed(autoRef, 5000);
            };
            if (accs.isEmpty()) { afterAcc.run(); return; }
            for (final CsProfiles.Account a : accs) {
                CsGhApi.listCodespaces(a.pat, a.id, a.login, (ok, csList, msg) -> {
                    if (!alive[0] || g != gen[0]) return;
                    if (ok && csList != null) for (CsGhApi.RemoteCs rc : csList) if (!remoteMap.containsKey(rc.name)) remoteMap.put(rc.name, rc);
                    if (!a.gistId.isEmpty()) {
                        CsGhApi.readTunnelMap(a.pat, a.gistId, (mok, mp, mmsg) -> {
                            if (!alive[0] || g != gen[0]) return;
                            for (Map.Entry<String, CsGhApi.TunnelInfo> en : mp.entrySet()) gistUrls.put(en.getKey(), en.getValue().url);
                            if (--remAcc[0] <= 0) afterAcc.run();
                        });
                    } else if (--remAcc[0] <= 0) afterAcc.run();
                });
            }
        };
        refBtn.setOnClickListener(v -> refresh[0].run());
        LinearLayout bot1 = new LinearLayout(c);
        TextView addM = Ui.pill(c, "+ Makine Ekle", 12, 0xFFFFFFFF, Ui.TEXT, 0);
        addM.setOnClickListener(v -> showEditMachineDialog(c, mgr, null, refresh[0]));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, Ui.dp(38), 1f); l1.rightMargin = Ui.dp(6); bot1.addView(addM, l1);
        final TextView patBtn = Ui.pill(c, "GitHub Hesaplari (" + mgr.cfg.profiles.accounts().size() + ")", 12, Ui.TEXT, Ui.BUBBLE, Ui.BORDER);
        patBtn.setOnClickListener(v -> showAccountsDialog(c, mgr, () -> { patBtn.setText("GitHub Hesaplari (" + mgr.cfg.profiles.accounts().size() + ")"); refresh[0].run(); }));
        bot1.addView(patBtn, new LinearLayout.LayoutParams(0, Ui.dp(38), 1f)); box.addView(bot1, lpTop(12));
        TextView cls = Ui.pill(c, "Kapat", 12.5f, Ui.MUTED, Ui.SURFACE, Ui.BORDER); cls.setOnClickListener(v -> d.dismiss());
        box.addView(cls, lpTop(6)); d.show(); refresh[0].run();
    }
    private static void addMachineRow(final Context c, final Dialog parentD, final CsManager mgr, final CsProfiles.Machine m, final String knownVm, final String gistUrl, final String pendingTask, final Runnable refresh, final Runnable onSync, LinearLayout list, final int g, final int[] gen, final boolean[] alive) {
        LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(Ui.dp(10), Ui.dp(9), Ui.dp(10), Ui.dp(9));
        boolean act = mgr.mode && m.id.equals(mgr.cfg.profiles.activeId());
        row.setBackground(Ui.ripple(Ui.round(act ? Ui.BUBBLE : Ui.SURFACE, 12, act ? Ui.ACCENT : Ui.BORDER, 1)));
        final View dot = new View(c); dot.setBackground(Ui.round(Ui.MUTED, 5, 0, 0));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(10), Ui.dp(10)); dl.rightMargin = Ui.dp(10); row.addView(dot, dl);
        LinearLayout mid = new LinearLayout(c); mid.setOrientation(LinearLayout.VERTICAL);
        mid.addView(Ui.text(c, m.display() + (act ? "  [Bagli]" : ""), 13f, Ui.TEXT));
        final TextView sub = Ui.text(c, (m.repo.isEmpty() ? m.url : m.repo) + " · test ediliyor...", 11f, Ui.MUTED);
        sub.setSingleLine(true); sub.setEllipsize(TextUtils.TruncateAt.END); mid.addView(sub, lpTop(2));
        row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView ed = Ui.pill(c, "Duzenle", 10.5f, Ui.MUTED, Ui.BUBBLE, 0);
        ed.setOnClickListener(v -> showEditMachineDialog(c, mgr, m, refresh)); row.addView(ed, new LinearLayout.LayoutParams(-2, -2));
        final CsGhApi.MachineStatus[] stHolder = {new CsGhApi.MachineStatus()};
        row.setOnClickListener(v -> showMachineConfirm(c, parentD, mgr, m, stHolder[0], pendingTask, refresh, onSync));
        list.addView(row, lpTop(6));
        CsGhApi.probeMachine(m, knownVm, gistUrl, mgr.cfg.profiles.patFor(m), ms -> {
            if (!alive[0] || g != gen[0]) return;
            stHolder[0] = ms; dot.setBackground(Ui.round(colorFor(ms.st), 5, 0, 0));
            String prefix = m.repo.isEmpty() ? "" : m.repo + " · ";
            sub.setText(prefix + ms.detail);
        });
    }
    private static void addUnregisteredRow(final Context c, final Dialog parentD, final CsManager mgr, final CsGhApi.RemoteCs rc, final Runnable refresh, LinearLayout list) {
        LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(Ui.dp(10), Ui.dp(9), Ui.dp(10), Ui.dp(9));
        row.setBackground(Ui.ripple(Ui.round(Ui.CODEBG, 12, Ui.BORDER, 1)));
        View dot = new View(c); int col = "Available".equalsIgnoreCase(rc.state) ? Ui.AMBER : Ui.RED; dot.setBackground(Ui.round(col, 5, 0, 0));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(10), Ui.dp(10)); dl.rightMargin = Ui.dp(10); row.addView(dot, dl);
        LinearLayout mid = new LinearLayout(c); mid.setOrientation(LinearLayout.VERTICAL);
        String nm = rc.displayName.isEmpty() ? rc.name : rc.displayName;
        mid.addView(Ui.text(c, nm + "  [GitHub]", 13f, Ui.TEXT));
        String subTxt = rc.repo + " · " + rc.state + (rc.accountLogin.isEmpty() ? "" : " · @" + rc.accountLogin) + " · Ekle/Token gir";
        TextView sub = Ui.text(c, subTxt, 11f, Ui.MUTED); sub.setSingleLine(true); sub.setEllipsize(TextUtils.TruncateAt.END); mid.addView(sub, lpTop(2));
        row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));
        row.setOnClickListener(v -> {
            CsProfiles.Machine nmM = new CsProfiles.Machine();
            nmM.label = nm; nmM.csName = rc.name; nmM.repo = rc.repo; nmM.accountId = rc.accountId; nmM.url = CsProfiles.defUrl(rc.name);
            showEditMachineDialog(c, mgr, nmM, refresh);
        });
        list.addView(row, lpTop(6));
    }
    private static void showMachineConfirm(final Context c, final Dialog parentD, final CsManager mgr, final CsProfiles.Machine m, final CsGhApi.MachineStatus ms, final String pendingTask, final Runnable refresh, final Runnable onSync) {
        LinearLayout box = CodeUi.dialogBox(c); final Dialog d = CodeUi.themedDialog(c, box);
        TextView tt = Ui.text(c, m.display(), 16.5f, Ui.TEXT); tt.setTypeface(Typeface.SERIF, Typeface.BOLD); box.addView(tt);
        CsProfiles.Account acc = mgr.cfg.profiles.accountFor(m); String pat = acc == null ? "" : acc.pat;
        boolean canVm = !m.csName.isEmpty() && !pat.isEmpty();
        String msg;
        if (ms.st == CsGhApi.ST_READY) msg = "Makine cevrimici (" + ms.detail + "). Baglanilsin mi?";
        else if (ms.st == CsGhApi.ST_CLOSING) msg = "Makine su an kapaniyor (" + ms.detail + "). Tam kapanmasi 15-30 sn surer.";
        else if (ms.st == CsGhApi.ST_VM_UP) msg = "Codespace VM acik (" + ms.detail + "). Ne yapilsin?";
        else if (ms.st == CsGhApi.ST_OFF) msg = m.display() + " su an kapali (" + ms.detail + ")." + (canVm ? " Baslatilip sunucuya baglanilsin mi?" : " Baslatmak icin GitHub PAT ekleyin.");
        else msg = "Durum: " + ms.detail;
        if (acc != null && acc.needsGistScope()) msg += "\n\nNot: Hesaptaki PAT\u0027ta gist izni eksik; tarayicisiz tunel icin PAT\u0027a gist ekleyin.";
        TextView mt = Ui.text(c, msg, 13, Ui.MUTED); mt.setLineSpacing(0, 1.28f); box.addView(mt, lpTop(8));
        if (ms.st == CsGhApi.ST_READY) {
            TextView b1 = Ui.pill(c, mgr.mode && m.id.equals(mgr.cfg.profiles.activeId()) ? "MCP Baslat / Gonder" : "Baglan", 13.5f, 0xFFFFFFFF, Ui.TEXT, 0);
            b1.setOnClickListener(v -> { d.dismiss(); parentD.dismiss(); mgr.connectMachine(m, ms.liveUrl, ms.cfUrl, pendingTask); if (onSync != null) onSync.run(); });
            box.addView(b1, lpTop(14));
        } else if (canVm && ms.st != CsGhApi.ST_CLOSING) {
            TextView b1 = Ui.pill(c, ms.st == CsGhApi.ST_VM_UP ? "Sunucuyu Bekle ve Baglan" : "Evet, Baslat ve Baglan", 13.5f, 0xFFFFFFFF, Ui.TEXT, 0);
            b1.setOnClickListener(v -> { d.dismiss(); parentD.dismiss(); runVmAction(c, mgr, m, true, pendingTask, onSync); });
            box.addView(b1, lpTop(14));
        } else if (ms.st != CsGhApi.ST_CLOSING && !m.bestUrl().isEmpty() && !m.token.isEmpty()) {
            TextView b1 = Ui.pill(c, "Yine de Baglanmayı Dene", 13, 0xFFFFFFFF, Ui.TEXT, 0);
            b1.setOnClickListener(v -> { d.dismiss(); parentD.dismiss(); mgr.connectMachine(m, "", "", pendingTask); if (onSync != null) onSync.run(); });
            box.addView(b1, lpTop(14));
        }
        if (canVm && ms.st != CsGhApi.ST_OFF && ms.st != CsGhApi.ST_CLOSING) {
            TextView bStop = Ui.pill(c, "Codespace\u0027i Durdur (Kapat)", 12.5f, Ui.RED, Ui.SURFACE, Ui.BORDER);
            bStop.setOnClickListener(v -> CodeUi.showConfirmDialog(c, "Makineyi Durdur", m.display() + " bulut makinesi kapatilsin mi?", "Evet, Durdur", "Vazgec", () -> { d.dismiss(); parentD.dismiss(); runVmAction(c, mgr, m, false, "", onSync); }));
            box.addView(bStop, lpTop(8));
        }
        TextView bEd = Ui.pill(c, "Makineyi Duzenle", 12.5f, Ui.TEXT, Ui.BUBBLE, Ui.BORDER);
        bEd.setOnClickListener(v -> { d.dismiss(); showEditMachineDialog(c, mgr, m, refresh); }); box.addView(bEd, lpTop(8));
        TextView bNo = Ui.pill(c, "Iptal", 12.5f, Ui.MUTED, Ui.SURFACE, Ui.BORDER); bNo.setOnClickListener(v -> d.dismiss()); box.addView(bNo, lpTop(6)); d.show();
    }
    public static void runVmAction(final Context c, final CsManager mgr, final CsProfiles.Machine m, final boolean start, final String task, final Runnable onSync) {
        LinearLayout box = CodeUi.dialogBox(c); final Dialog d = CodeUi.themedDialog(c, box); d.setCancelable(false);
        TextView tt = Ui.text(c, start ? "Codespace Baslatiliyor" : "Codespace Durduruluyor", 16, Ui.TEXT); tt.setTypeface(Typeface.SERIF, Typeface.BOLD); box.addView(tt);
        final TextView st = Ui.text(c, "Hazirlaniyor...", 13, Ui.MUTED); st.setLineSpacing(0, 1.28f); box.addView(st, lpTop(8));
        final TextView bgBtn = Ui.pill(c, "Arka Planda Bekle", 12.5f, Ui.TEXT, Ui.BUBBLE, Ui.BORDER);
        bgBtn.setOnClickListener(v -> d.dismiss()); box.addView(bgBtn, lpTop(14));
        final TextView cBtn = Ui.pill(c, "Islemi Iptal Et", 12.5f, Ui.RED, Ui.SURFACE, Ui.BORDER);
        cBtn.setOnClickListener(v -> { mgr.cancelVmOp(); d.dismiss(); if (onSync != null) onSync.run(); }); box.addView(cBtn, lpTop(6)); d.show();
        CsManager.VmCb cb = new CsManager.VmCb() {
            @Override public void onStep(String msg) { if (d.isShowing()) st.setText(msg); }
            @Override public void onDone(boolean ok, String msg) {
                if (onSync != null) onSync.run();
                if (!d.isShowing()) { if (ok) Toast.makeText(c, msg, Toast.LENGTH_SHORT).show(); return; }
                if (ok) { d.dismiss(); Toast.makeText(c, msg, Toast.LENGTH_SHORT).show(); }
                else { st.setText("Hata: " + msg); st.setTextColor(Ui.RED); bgBtn.setVisibility(View.GONE); cBtn.setText("Kapat"); cBtn.setOnClickListener(v -> d.dismiss()); }
            }
        };
        if (start) mgr.startAndConnect(m, task, cb); else mgr.stopMachine(m, cb);
    }
    public static void showExitChoice(final Context c, final CsManager mgr, final CsProfiles.Machine m, final boolean hasMsgs, final Runnable onSync) {
        LinearLayout box = CodeUi.dialogBox(c); final Dialog d = CodeUi.themedDialog(c, box);
        TextView tt = Ui.text(c, "Codespaces Kapat", 16.5f, Ui.TEXT); tt.setTypeface(Typeface.SERIF, Typeface.BOLD); box.addView(tt);
        TextView mt = Ui.text(c, "Sadece sohbet modundan mi cikilsin, yoksa bulut makinesi (" + m.display() + ") de durdurulsun mu?", 13, Ui.MUTED); mt.setLineSpacing(0, 1.28f); box.addView(mt, lpTop(8));
        TextView b1 = Ui.pill(c, "Sadece Moddan Cik (VM acik kalsin)", 13, Ui.TEXT, Ui.BUBBLE, Ui.BORDER);
        b1.setOnClickListener(v -> { d.dismiss(); mgr.deactivate(true, hasMsgs); if (onSync != null) onSync.run(); }); box.addView(b1, lpTop(14));
        TextView b2 = Ui.pill(c, "Modu Kapat ve Codespace\u0027i Durdur", 13, 0xFFFFFFFF, Ui.RED, 0);
        b2.setOnClickListener(v -> { d.dismiss(); runVmAction(c, mgr, m, false, "", onSync); }); box.addView(b2, lpTop(8));
        TextView b3 = Ui.pill(c, "Iptal", 12.5f, Ui.MUTED, Ui.SURFACE, Ui.BORDER); b3.setOnClickListener(v -> d.dismiss()); box.addView(b3, lpTop(8)); d.show();
    }
    private static void showEditMachineDialog(final Context c, final CsManager mgr, final CsProfiles.Machine existing, final Runnable onSaved) {
        LinearLayout box = CodeUi.dialogBox(c); final Dialog d = CodeUi.themedDialog(c, box);
        final boolean isNew = existing == null || existing.id.isEmpty();
        TextView tt = Ui.text(c, isNew ? "Makine Ekle" : "Makineyi Duzenle", 16.5f, Ui.TEXT); tt.setTypeface(Typeface.SERIF, Typeface.BOLD); box.addView(tt);
        final EditText edPaste = inp(c, "Hizli yapistir (URL: ... / TOKEN: ...)", "", true);
        final EditText edLbl = inp(c, "Makine etiketi (orn: Raphael-2)", existing == null ? "" : existing.label, false);
        final EditText edCs = inp(c, "Codespace adi (orn: stunning-fiesta-...)", existing == null ? "" : existing.csName, false);
        final EditText edUrl = inp(c, "https://...-7788.app.github.dev", existing == null ? "" : existing.url, false);
        final EditText edTok = inp(c, "Sunucu Bearer Token (secret.key)", existing == null ? "" : existing.token, false);
        final String[] autoUrl = {CsProfiles.defUrl(edCs.getText().toString())};
        edCs.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int k) {}
            public void onTextChanged(CharSequence s, int a, int b, int k) {}
            public void afterTextChanged(Editable e) {
                String cur = edUrl.getText().toString().trim(), nu = CsProfiles.defUrl(e.toString());
                if (cur.isEmpty() || cur.equals(autoUrl[0])) edUrl.setText(nu); autoUrl[0] = nu;
            }
        });
        edPaste.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int k) {}
            public void onTextChanged(CharSequence s, int a, int b, int k) {}
            public void afterTextChanged(Editable e) {
                String[] kv = CsConfig.parseQuickPaste(e.toString()); if (kv == null) return;
                if (!kv[0].isEmpty()) { edUrl.setText(kv[0]); String cs = CsProfiles.extractCs(kv[0]); if (!cs.isEmpty() && edCs.getText().toString().trim().isEmpty()) edCs.setText(cs); }
                if (!kv[1].isEmpty()) edTok.setText(kv[1]);
            }
        });
        box.addView(edPaste, lpTop(8)); box.addView(edLbl, lpTop(6)); box.addView(edCs, lpTop(6)); box.addView(edUrl, lpTop(6)); box.addView(edTok, lpTop(6));
        final List<CsProfiles.Account> accs = mgr.cfg.profiles.accounts();
        final String[] selAcc = {existing == null ? "" : existing.accountId};
        final TextView accBtn = Ui.pill(c, "", 12, Ui.TEXT, Ui.BUBBLE, Ui.BORDER);
        Runnable updAcc = () -> { CsProfiles.Account a = selAcc[0].isEmpty() ? null : mgr.cfg.profiles.findAccount(selAcc[0]); accBtn.setText("GitHub PAT: " + (a != null ? a.display() : (accs.isEmpty() ? "Yok" : "Varsayilan (" + accs.get(0).display() + ")")) + "  \u25be"); };
        updAcc.run();
        accBtn.setOnClickListener(v -> {
            if (accs.isEmpty()) { Toast.makeText(c, "Once GitHub Hesaplari ekranindan PAT ekleyin", Toast.LENGTH_SHORT).show(); return; }
            LinearLayout b2 = CodeUi.dialogBox(c); final Dialog d2 = CodeUi.themedDialog(c, b2);
            b2.addView(Ui.text(c, "PAT Hesabi Sec", 15, Ui.TEXT));
            TextView def = Ui.pill(c, "Varsayilan (Ilk PAT)", 12.5f, Ui.TEXT, Ui.SURFACE, Ui.BORDER);
            def.setOnClickListener(v2 -> { selAcc[0] = ""; updAcc.run(); d2.dismiss(); }); b2.addView(def, lpTop(8));
            for (final CsProfiles.Account a : accs) {
                TextView row = Ui.pill(c, a.display(), 12.5f, Ui.TEXT, Ui.SURFACE, Ui.BORDER);
                row.setOnClickListener(v2 -> { selAcc[0] = a.id; updAcc.run(); d2.dismiss(); }); b2.addView(row, lpTop(6));
            }
            d2.show();
        }); box.addView(accBtn, lpTop(8));
        TextView sv = Ui.pill(c, "Kaydet", 13, 0xFFFFFFFF, Ui.TEXT, 0);
        sv.setOnClickListener(v -> {
            CsProfiles.Machine m = existing == null ? new CsProfiles.Machine() : existing;
            m.label = edLbl.getText().toString().trim(); m.csName = edCs.getText().toString().trim();
            m.url = CsConfig.normUrl(edUrl.getText().toString()); m.token = edTok.getText().toString().trim(); m.accountId = selAcc[0];
            if (m.url.isEmpty() && m.csName.isEmpty()) { Toast.makeText(c, "Codespace adi veya URL gerekli", Toast.LENGTH_SHORT).show(); return; }
            mgr.cfg.profiles.saveMachine(m); d.dismiss(); if (onSaved != null) onSaved.run();
        }); box.addView(sv, lpTop(10));
        if (!isNew) {
            TextView dl = Ui.pill(c, "Profili Sil", 12, Ui.RED, Ui.SURFACE, Ui.BORDER);
            dl.setOnClickListener(v -> CodeUi.showConfirmDialog(c, "Profili Sil", existing.display() + " listeden kaldirilsin mi?", "Sil", "Vazgec", () -> { mgr.cfg.profiles.deleteMachine(existing.id); d.dismiss(); if (onSaved != null) onSaved.run(); }));
            box.addView(dl, lpTop(6));
        }
        TextView no = Ui.pill(c, "Iptal", 12.5f, Ui.MUTED, Ui.SURFACE, Ui.BORDER); no.setOnClickListener(v -> d.dismiss()); box.addView(no, lpTop(6)); d.show();
    }
    public static void showAccountsDialog(final Context c, final CsManager mgr, final Runnable onChanged) {
        LinearLayout box = CodeUi.dialogBox(c); final Dialog d = CodeUi.themedDialog(c, box);
        TextView tt = Ui.text(c, "GitHub Hesaplari (PAT)", 16.5f, Ui.TEXT); tt.setTypeface(Typeface.SERIF, Typeface.BOLD); box.addView(tt);
        TextView hint = Ui.text(c, "PAT alma: GitHub > Settings > Developer settings > Tokens (classic) > repo + codespace + gist sec.", 11, Ui.MUTED); box.addView(hint, lpTop(4));
        ScrollView sv = CodeUi.maxScroll(c, 240); final LinearLayout list = new LinearLayout(c); list.setOrientation(LinearLayout.VERTICAL); sv.addView(list, new ViewGroup.LayoutParams(-1, -2));
        box.addView(sv, lpTop(10));
        final Runnable[] ref = new Runnable[1];
        ref[0] = () -> {
            list.removeAllViews(); List<CsProfiles.Account> accs = mgr.cfg.profiles.accounts();
            if (accs.isEmpty()) { list.addView(Ui.text(c, "Kayitli GitHub PAT yok.", 12, Ui.MUTED)); return; }
            for (final CsProfiles.Account a : accs) {
                LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(Ui.dp(10), Ui.dp(8), Ui.dp(10), Ui.dp(8));
                row.setBackground(Ui.ripple(Ui.round(Ui.SURFACE, 10, Ui.BORDER, 1)));
                LinearLayout col = new LinearLayout(c); col.setOrientation(LinearLayout.VERTICAL);
                col.addView(Ui.text(c, a.display(), 12.5f, Ui.TEXT));
                String scTxt = a.needsGistScope() ? "Uyari: gist izni eksik! (GitHub\u0027da gist ekle)" : (a.scopes.isEmpty() ? "Kapsam test edilmedi" : "Izin: " + a.scopes);
                col.addView(Ui.text(c, scTxt, 10.5f, a.needsGistScope() ? Ui.RED : Ui.MUTED), lpTop(2));
                row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView tst = Ui.pill(c, "Test", 10.5f, Ui.TEXT, Ui.BUBBLE, 0);
                tst.setOnClickListener(v -> {
                    Toast.makeText(c, "Test ediliyor...", Toast.LENGTH_SHORT).show();
                    CsGhApi.testPat(a.pat, (ok, lg, sc, msg) -> {
                        if (ok) { a.login = lg; a.scopes = sc; mgr.cfg.profiles.saveAccount(a); ref[0].run(); if (onChanged != null) onChanged.run(); }
                        Toast.makeText(c, ok ? ("OK: " + sc) : msg, Toast.LENGTH_SHORT).show();
                    });
                });
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2); tl.rightMargin = Ui.dp(6); row.addView(tst, tl);
                TextView del = Ui.pill(c, "Sil", 10.5f, Ui.RED, Ui.BUBBLE, 0);
                del.setOnClickListener(v -> { mgr.cfg.profiles.deleteAccount(a.id); ref[0].run(); if (onChanged != null) onChanged.run(); });
                row.addView(del, new LinearLayout.LayoutParams(-2, -2)); list.addView(row, lpTop(6));
            }
        };
        TextView add = Ui.pill(c, "+ PAT Hesabi Ekle", 12.5f, 0xFFFFFFFF, Ui.TEXT, 0);
        add.setOnClickListener(v -> showAddPatDialog(c, mgr, () -> { ref[0].run(); if (onChanged != null) onChanged.run(); })); box.addView(add, lpTop(10));
        TextView cls = Ui.pill(c, "Kapat", 12.5f, Ui.MUTED, Ui.SURFACE, Ui.BORDER); cls.setOnClickListener(v -> d.dismiss()); box.addView(cls, lpTop(6)); ref[0].run(); d.show();
    }
    private static void showAddPatDialog(final Context c, final CsManager mgr, final Runnable onAdded) {
        LinearLayout box = CodeUi.dialogBox(c); final Dialog d = CodeUi.themedDialog(c, box);
        TextView tt = Ui.text(c, "GitHub PAT Ekle", 16, Ui.TEXT); tt.setTypeface(Typeface.SERIF, Typeface.BOLD); box.addView(tt);
        final EditText edLbl = inp(c, "Hesap etiketi (orn: Ana Hesap)", "", false);
        final EditText edPat = inp(c, "ghp_... veya github_pat_...", "", false);
        box.addView(edLbl, lpTop(8)); box.addView(edPat, lpTop(6));
        final TextView st = Ui.text(c, "", 11.5f, Ui.MUTED); box.addView(st, lpTop(6));
        final TextView ok = Ui.pill(c, "Dogrula ve Kaydet", 13, 0xFFFFFFFF, Ui.TEXT, 0);
        ok.setOnClickListener(v -> {
            final String pat = edPat.getText().toString().trim(); if (pat.isEmpty()) { Toast.makeText(c, "PAT girin", Toast.LENGTH_SHORT).show(); return; }
            ok.setEnabled(false); st.setText("GitHub dogrulaniyor..."); st.setTextColor(Ui.AMBER);
            CsGhApi.testPat(pat, (valid, login, scopes, msg) -> {
                ok.setEnabled(true);
                if (!valid) { st.setText(msg); st.setTextColor(Ui.RED); return; }
                CsProfiles.Account a = new CsProfiles.Account();
                a.label = edLbl.getText().toString().trim(); a.pat = pat; a.login = login; a.scopes = scopes;
                mgr.cfg.profiles.saveAccount(a); d.dismiss(); if (onAdded != null) onAdded.run();
                Toast.makeText(c, "Hesap eklendi: @" + login + (a.needsGistScope() ? " (gist izni eksik!)" : ""), Toast.LENGTH_LONG).show();
            });
        }); box.addView(ok, lpTop(10));
        TextView no = Ui.pill(c, "Iptal", 12.5f, Ui.MUTED, Ui.SURFACE, Ui.BORDER); no.setOnClickListener(v -> d.dismiss()); box.addView(no, lpTop(6)); d.show();
    }
}
