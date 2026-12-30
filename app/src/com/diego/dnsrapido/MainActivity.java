package com.diego.dnsrapido;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    static final int BG = 0xFF0F172A, CARD = 0xFF1E293B, TXT = 0xFFF1F5F9,
            MUT = 0xFF94A3B8, ACC = 0xFF38BDF8, OK = 0xFF4ADE80, WARN = 0xFFFACC15,
            CUR = 0xFF14532D;

    static class Server {
        String name, ip, ipv6, dot, doh, note;
        DnsMeasurement.Stats udp, https;
        DnsMeasurement.Stats stats(boolean dohMode) { return dohMode ? https : udp; }
        TextView details;
        TextView result, badge; ProgressBar bar; LinearLayout card;
        Server(String n, String ip, String ipv6, String dot, String doh, String note) {
            this.name = n; this.ip = ip; this.ipv6 = ipv6;
            this.dot = dot; this.doh = doh; this.note = note;
        }
    }

    final List<Server> servers = new ArrayList<>(Arrays.asList(
        new Server("Cloudflare", "1.1.1.1", "2606:4700:4700::1111", "one.one.one.one", "https://cloudflare-dns.com/dns-query", "Um dos mais rápidos do mundo"),
        new Server("Google", "8.8.8.8", "2001:4860:4860::8888", "dns.google", "https://dns.google/dns-query", "O mais usado do mundo"),
        new Server("Quad9", "9.9.9.9", "2620:fe::fe", "dns.quad9.net", "https://dns.quad9.net/dns-query", "Bloqueia domínios maliciosos"),
        new Server("AdGuard", "94.140.14.14", "2a10:50c0::ad1:ff", "dns.adguard-dns.com", "https://dns.adguard-dns.com/dns-query", "Bloqueia anúncios e rastreadores"),
        new Server("GigaDNS 🇧🇷", "189.38.95.95", "2804:10:10::10", "—", "—", "Brasileiro (Kinghost), servidor no Brasil"),
        new Server("UOL 🇧🇷", "200.221.11.100", "—", "—", "—", "Brasileiro (UOL)"),
        new Server("OpenDNS", "208.67.222.222", "2620:119:35::35", "—", "https://doh.opendns.com/dns-query", "Cisco, filtro de conteúdo"),
        new Server("NextDNS", "45.90.28.0", "2a07:a8c0::", "dns.nextdns.io", "https://dns.nextdns.io/dns-query", "Perfil personalizável (requer ID p/ regras)"),
        new Server("Control D", "76.76.2.0", "2606:1a40::", "p0.freedns.controld.com", "https://freedns.controld.com/p0", "Sem filtro, foco em velocidade"),
        new Server("CleanBrowsing", "185.228.168.9", "2a0d:2a00:1::2", "security-filter-dns.cleanbrowsing.org", "https://doh.cleanbrowsing.org/doh/security-filter/", "Filtro de segurança"),
        new Server("Mullvad", "194.242.2.2", "2a07:e340::2", "dns.mullvad.net", "https://dns.mullvad.net/dns-query", "Privacidade, sem registros"),
        new Server("Comodo", "8.26.56.26", "—", "—", "—", "Filtro de segurança"),
        new Server("Yandex", "77.88.8.8", "2a02:6b8::feed:0ff", "common.dot.dns.yandex.net", "https://common.doh.dns.yandex.net/dns-query", "Rússia"),
        new Server("Alibaba", "223.5.5.5", "2400:3200::1", "dns.alidns.com", "https://dns.alidns.com/dns-query", "Ásia")
    ));
    static final String[] DOMAINS = {"google.com","youtube.com","wikipedia.org","github.com","cloudflare.com","uol.com.br"};
    LinearLayout list, historyBox; Button testBtn, modeBtn, shareBtn;
    TextView status, currentDns;
    boolean dohMode = false;
    String udpDate, httpsDate;
    String lastShareText = null;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(r)); return g;
    }
    TextView tv(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    Button btn(String s, int bg, int fg) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(fg); b.setTextSize(13);
        b.setBackground(round(bg, 10)); b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        lp.setMargins(0, dp(6), dp(8), 0); b.setLayoutParams(lp);
        b.setPadding(dp(14), 0, dp(14), 0);
        return b;
    }
    void copy(String label, String value) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(label, value));
        Toast.makeText(this, "Copiado: " + value, Toast.LENGTH_SHORT).show();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        sv.addView(root);

        root.addView(tv("🌐 DNS Rápido", 26, TXT, true));
        TextView sub = tv("Teste real de latência de resolução DNS. Isso mede quanto o DNS demora pra responder "
                + "— não é velocidade de download. O mais rápido na sua rede aparece no topo depois do teste.",
                13, MUT, false);
        sub.setPadding(0, dp(6), 0, dp(12)); root.addView(sub);

        // ---- DNS atual ----
        LinearLayout curCard = new LinearLayout(this);
        curCard.setOrientation(LinearLayout.VERTICAL);
        curCard.setBackground(round(0xFF172554, 14));
        curCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        curCard.addView(tv("📍 Seu DNS atual", 16, TXT, true));
        currentDns = tv("lendo…", 13, TXT, false);
        currentDns.setPadding(0, dp(6), 0, 0);
        curCard.addView(currentDns);
        Button refresh = btn("Atualizar", 0xFF334155, ACC);
        refresh.setOnClickListener(v -> refreshCurrentDns());
        curCard.addView(refresh);
        root.addView(curCard);

        testBtn = btn("▶  Testar todos", ACC, 0xFF082F49);
        testBtn.setTextSize(16);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        blp.setMargins(0, dp(14), 0, 0);
        testBtn.setLayoutParams(blp);
        testBtn.setOnClickListener(v -> runTests());
        root.addView(testBtn);

        LinearLayout row = new LinearLayout(this);
        modeBtn = btn("Modo: UDP (porta 53)", CARD, ACC);
        modeBtn.setOnClickListener(v -> {
            dohMode = !dohMode;
            showResults(dohMode, false);
            modeBtn.setText(dohMode ? "Modo: DoH (HTTPS)" : "Modo: UDP (porta 53)");
        });
        shareBtn = btn("Compartilhar resultado", CARD, TXT);
        shareBtn.setEnabled(false);
        shareBtn.setOnClickListener(v -> shareResult());
        row.addView(modeBtn); row.addView(shareBtn); root.addView(row);

        LinearLayout row2 = new LinearLayout(this);
        Button priv = btn("⚙ Abrir DNS privado", CARD, ACC);
        priv.setOnClickListener(v -> openPrivateDns());
        Button cfg = btn("Configurações", CARD, TXT);
        cfg.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));
        row2.addView(priv); row2.addView(cfg); root.addView(row2);

        TextView how = tv("Como usar: toque em “Copiar DNS privado”, abra o DNS privado nas configurações, "
                + "escolha “Nome do host do provedor de DNS privado” e cole o hostname. "
                + "No modo DoH o teste vai por HTTPS (inclui a conexão segura; a 1ª rodada é aquecimento e é descartada).",
                12, MUT, false);
        how.setPadding(0, dp(10), 0, dp(4)); root.addView(how);

        status = tv("", 13, WARN, true); status.setPadding(0, dp(8), 0, 0);
        root.addView(status);

        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);
        for (Server s : servers) list.addView(makeCard(s));

        TextView histTitle = tv("🕘 Histórico de testes", 16, TXT, true);
        histTitle.setPadding(0, dp(20), 0, dp(4));
        root.addView(histTitle);
        historyBox = new LinearLayout(this);
        historyBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(historyBox);
        renderHistory();

        setContentView(sv);
        refreshCurrentDns();
    }

    // ---- DNS atual ----
    void refreshCurrentDns() {
        StringBuilder sb = new StringBuilder();
        String privHost = null; boolean privActive = false;
        List<String> dnsServers = new ArrayList<>();

        // 1) LinkProperties (pode exigir permissão em alguns aparelhos)
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network net = cm.getActiveNetwork();
            LinkProperties lp = net != null ? cm.getLinkProperties(net) : null;
            if (lp != null) {
                privActive = lp.isPrivateDnsActive();
                privHost = lp.getPrivateDnsServerName();
                for (InetAddress a : lp.getDnsServers()) dnsServers.add(a.getHostAddress());
            }
        } catch (Exception ignored) {}

        // 2) Fallback: configurações globais do DNS privado (legível sem permissão)
        if (privHost == null) {
            try {
                String mode = Settings.Global.getString(getContentResolver(), "private_dns_mode");
                String spec = Settings.Global.getString(getContentResolver(), "private_dns_specifier");
                if ("hostname".equals(mode) && spec != null && !spec.isEmpty()) {
                    privActive = true; privHost = spec;
                } else if ("opportunistic".equals(mode)) {
                    sb.append("DNS privado: automático (oportunista)\n");
                } else if ("off".equals(mode)) {
                    sb.append("DNS privado: desligado\n");
                }
            } catch (Exception ignored) {}
        }

        if (privActive && privHost != null) {
            sb.append("DNS privado ativo: ").append(privHost).append("\n");
        } else if (sb.length() == 0) {
            sb.append("DNS privado: não ativo / não informado\n");
        }
        if (!dnsServers.isEmpty()) {
            sb.append("Servidores da rede: ").append(String.join(", ", dnsServers));
        } else {
            sb.append("Servidores da rede: o Android não liberou a leitura sem permissão extra.");
        }
        currentDns.setText(sb.toString().trim());

        // Destaca na lista se for um servidor conhecido
        for (Server s : servers) {
            boolean isCurrent = (privHost != null && privHost.equalsIgnoreCase(s.dot))
                    || dnsServers.contains(s.ip)
                    || (!"—".equals(s.ipv6) && dnsServers.contains(s.ipv6));
            if (s.badge != null) s.badge.setVisibility(isCurrent ? View.VISIBLE : View.GONE);
            if (s.card != null) s.card.setBackground(round(isCurrent ? CUR : CARD, 14));
        }
    }

    LinearLayout makeCard(Server s) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(CARD, 14));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0); card.setLayoutParams(lp);
        s.card = card;

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = tv(s.name, 17, TXT, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(name);
        s.result = tv("não testado", 14, MUT, true);
        head.addView(s.result);
        card.addView(head);
        s.details = tv("", 12, MUT, false);
        s.details.setVisibility(View.GONE);
        card.addView(s.details);

        s.badge = tv("✔ você está usando este", 12, OK, true);
        s.badge.setVisibility(View.GONE);
        card.addView(s.badge);

        s.bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        s.bar.setMax(300); s.bar.setProgress(0);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        bp.setMargins(0, dp(8), 0, dp(8)); s.bar.setLayoutParams(bp);
        card.addView(s.bar);

        card.addView(tv(s.note, 12, MUT, false));
        card.addView(tv("IPv4: " + s.ip, 13, TXT, false));
        if (!"—".equals(s.ipv6)) card.addView(tv("IPv6: " + s.ipv6, 12, MUT, false));
        card.addView(tv("DNS privado (DoT): " + s.dot, 13, TXT, false));
        if (!"—".equals(s.doh)) card.addView(tv("DoH: " + s.doh, 12, MUT, false));

        LinearLayout row = new LinearLayout(this);
        if (!"—".equals(s.dot)) {
            Button c1 = btn("Copiar DNS privado", 0xFF334155, ACC);
            c1.setOnClickListener(v -> copy("DNS privado", s.dot));
            row.addView(c1);
        }
        Button c2 = btn("Copiar IP", 0xFF334155, TXT);
        c2.setOnClickListener(v -> copy("IP DNS", s.ip));
        row.addView(c2);
        if (!"—".equals(s.ipv6)) {
            Button c3 = btn("Copiar IPv6", 0xFF334155, TXT);
            c3.setOnClickListener(v -> copy("IPv6 DNS", s.ipv6));
            row.addView(c3);
        }
        card.addView(row);
        return card;
    }

    void openPrivateDns() {
        String[] actions = {
            "android.settings.PRIVATE_DNS_SETTINGS",
            Settings.ACTION_WIRELESS_SETTINGS,
            Settings.ACTION_SETTINGS
        };
        for (String a : actions) {
            try { startActivity(new Intent(a)); return; }
            catch (Exception ignored) {}
        }
        Toast.makeText(this, "Não consegui abrir as configurações", Toast.LENGTH_LONG).show();
    }

    // ---- consultas DNS ----
    DnsMeasurement queryUdp(String ip, String domain, Random rnd) {
        try (DatagramSocket sock = new DatagramSocket()) {
            int id = rnd.nextInt(65536);
            byte[] query = DnsMeasurement.query(domain, id);
            sock.connect(InetAddress.getByName(ip), 53);
            sock.setSoTimeout(2000);
            byte[] buf = new byte[65535];
            DatagramPacket reply = new DatagramPacket(buf, buf.length);
            long start = System.nanoTime();
            sock.send(new DatagramPacket(query, query.length));
            sock.receive(reply);
            return DnsMeasurement.response(buf, reply.getLength(), domain, id, System.nanoTime() - start);
        } catch (Exception e) {
            return DnsMeasurement.exception(e);
        }
    }

    DnsMeasurement queryDoh(String dohUrl, String domain, Random rnd) {
        HttpURLConnection conn = null;
        try {
            int id = rnd.nextInt(65536);
            byte[] query = DnsMeasurement.query(domain, id);
            conn = (HttpURLConnection) new URL(dohUrl).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/dns-message");
            conn.setRequestProperty("Accept", "application/dns-message");
            long start = System.nanoTime();
            try (OutputStream out = conn.getOutputStream()) { out.write(query); }
            int statusCode = conn.getResponseCode();
            if (statusCode != 200) return DnsMeasurement.failure("HTTP " + statusCode);
            String type = conn.getContentType();
            if (type == null || !"application/dns-message".equalsIgnoreCase(type.split(";", 2)[0].trim()))
                return DnsMeasurement.failure(DnsMeasurement.INVALID);
            try (InputStream input = conn.getInputStream()) {
                return DnsMeasurement.readDoh(input, conn.getContentLengthLong(), domain, id, start);
            }
        } catch (Exception e) {
            return DnsMeasurement.exception(e);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    static String protocol(boolean doh) { return doh ? "DoH (HTTPS)" : "DNS UDP/53"; }

    void resetCards(boolean doh, boolean running) {
        shareBtn.setEnabled(false);
        lastShareText = null;
        list.removeAllViews();
        for (Server s : servers) {
            list.addView(s.card);
            s.result.setText(doh && "—".equals(s.doh) ? "sem DoH" : running ? "…" : "não testado");
            s.result.setTextColor(MUT);
            s.details.setVisibility(View.GONE);
            s.bar.setProgress(0);
        }
    }

    void runTests() {
        final boolean doh = dohMode;
        final int rounds = doh ? 4 : 6;
        testBtn.setEnabled(false);
        modeBtn.setEnabled(false);
        resetCards(doh, true);
        status.setText("Testando " + protocol(doh) + "… (" + rounds + " rodadas por servidor)");
        ExecutorService pool = Executors.newFixedThreadPool(4);
        AtomicInteger remaining = new AtomicInteger(servers.size());
        for (Server s : servers) {
            pool.execute(() -> {
                boolean supported = !doh || !"—".equals(s.doh);
                DnsMeasurement.Stats stats = new DnsMeasurement.Stats();
                if (supported) {
                    Random rnd = new Random();
                    // A primeira consulta apenas aquece a conexão.
                    if (doh) queryDoh(s.doh, DOMAINS[0], rnd);
                    else queryUdp(s.ip, DOMAINS[0], rnd);
                    for (int i = 0; i < rounds; i++) {
                        String domain = DOMAINS[i % DOMAINS.length];
                        stats.add(doh ? queryDoh(s.doh, domain, rnd) : queryUdp(s.ip, domain, rnd));
                        final int done = i + 1;
                        runOnUiThread(() -> s.result.setText(done + "/" + rounds + "…"));
                    }
                }
                runOnUiThread(() -> {
                    if (doh) s.https = stats; else s.udp = stats;
                    if (supported) display(s, doh, "");
                    if (remaining.decrementAndGet() == 0) {
                        showResults(doh, true);
                        testBtn.setEnabled(true);
                        modeBtn.setEnabled(true);
                        refreshCurrentDns();
                    }
                });
            });
        }
        pool.shutdown();
    }

    String display(Server s, boolean doh, String rank) {
        DnsMeasurement.Stats stats = s.stats(doh);
        double median = stats.median();
        String value = stats.hasData() ? String.format("%.0f ms", median) : "sem sucesso";
        s.result.setText(rank + value);
        s.result.setTextColor(median < 50 ? OK : median < 120 ? WARN : 0xFFF87171);
        s.bar.setProgress(stats.hasData() ? (int) Math.min(300, median) : 0);
        String details = stats.details();
        s.details.setText(protocol(doh) + " · " + details);
        s.details.setVisibility(View.VISIBLE);
        return rank + s.name + (stats.hasData() ? " · mediana " + value : "") + " · " + details;
    }

    void showResults(boolean doh, boolean save) {
        String date = doh ? httpsDate : udpDate;
        if (save) {
            date = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date());
            if (doh) httpsDate = date; else udpDate = date;
        }
        if (date == null) {
            resetCards(doh, false);
            status.setText(protocol(doh) + " · ainda não testado");
            return;
        }
        List<Server> sorted = new ArrayList<>(servers);
        // Double.compare põe NaN (nenhum sucesso) depois de qualquer mediana válida.
        Collections.sort(sorted, (a, b) -> Double.compare(a.stats(doh).median(), b.stats(doh).median()));
        list.removeAllViews();
        int rank = 1;
        StringBuilder share = new StringBuilder("🌐 DNS Rápido — " + protocol(doh) + " em " + date);
        for (Server s : sorted) {
            list.addView(s.card);
            if (s.stats(doh).attempts == 0) {
                s.result.setText("sem DoH");
                s.result.setTextColor(MUT);
                s.details.setVisibility(View.GONE);
                s.bar.setProgress(0);
                continue;
            }
            String prefix = s.stats(doh).hasData() ? (rank++) + "º " : "";
            share.append("\n").append(display(s, doh, prefix));
        }
        Server best = sorted.get(0);
        String summary = best.stats(doh).hasData()
                ? "🏆 Menor mediana: " + best.name + String.format(" (%.0f ms)", best.stats(doh).median())
                : "Nenhuma resolução bem-sucedida.";
        status.setText(protocol(doh) + " · " + summary);
        lastShareText = share.toString();
        shareBtn.setEnabled(true);
        if (save) {
            saveHistory(doh, sorted);
            renderHistory();
        }
    }

    // ---- histórico (local) ----
    void saveHistory(boolean doh, List<Server> sorted) {
        String date = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(new Date());
        StringBuilder entry = new StringBuilder();
        entry.append(date).append(" · ").append(protocol(doh)).append(" · ");
        int shown = 0;
        for (Server s : sorted) {
            DnsMeasurement.Stats stats = s.stats(doh);
            if (!stats.hasData() || shown >= 3) continue;
            if (shown > 0) entry.append(", ");
            entry.append(s.name).append(" ").append(String.format("mediana %.0f ms · p95 %.0f ms · sucesso %.0f%%",
                    stats.median(), stats.p95(), stats.success()));
            shown++;
        }
        if (shown == 0) entry.append("nenhuma resolução bem-sucedida");
        SharedPreferences prefs = getSharedPreferences("dnsrapido", MODE_PRIVATE);
        String old = prefs.getString("history", "");
        String[] lines = old.isEmpty() ? new String[0] : old.split("\n");
        StringBuilder all = new StringBuilder(entry.toString());
        for (int i = 0; i < Math.min(lines.length, 4); i++) {
            all.append("\n").append(lines[i]);
        }
        prefs.edit().putString("history", all.toString()).apply();
    }

    void renderHistory() {
        historyBox.removeAllViews();
        SharedPreferences prefs = getSharedPreferences("dnsrapido", MODE_PRIVATE);
        String hist = prefs.getString("history", "");
        if (hist.isEmpty()) {
            historyBox.addView(tv("Nenhum teste ainda. Os últimos resultados ficam salvos aqui, só no aparelho.",
                    12, MUT, false));
            return;
        }
        for (String line : hist.split("\n")) {
            TextView t = tv("• " + line, 13, TXT, false);
            t.setPadding(0, dp(3), 0, dp(3));
            historyBox.addView(t);
        }
    }

    void shareResult() {
        if (lastShareText == null) return;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, lastShareText);
        startActivity(Intent.createChooser(i, "Compartilhar resultado"));
    }
}
