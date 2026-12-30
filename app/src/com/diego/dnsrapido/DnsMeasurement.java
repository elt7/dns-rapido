package com.diego.dnsrapido;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Parser das consultas A/IN do app e estatísticas de uma rodada de um servidor. */
final class DnsMeasurement {
    static final String INVALID = "resposta inválida";
    static final String TIMEOUT = "timeout";
    static final String NETWORK = "rede/socket";
    private static final String[] RCODES = {
        "NOERROR", "FORMERR", "SERVFAIL", "NXDOMAIN", "NOTIMP", "REFUSED",
        "YXDOMAIN", "YXRRSET", "NXRRSET", "NOTAUTH", "NOTZONE", "DSOTYPENI"
    };

    final String error;
    final double ms;

    private DnsMeasurement(String error, double ms) {
        this.error = error;
        this.ms = ms;
    }

    static DnsMeasurement failure(String reason) {
        return new DnsMeasurement(reason, Double.NaN);
    }

    static DnsMeasurement exception(Exception e) {
        if (e instanceof SocketTimeoutException) return failure(TIMEOUT);
        if (e instanceof EOFException || e instanceof java.net.ProtocolException) return failure(INVALID);
        return failure(NETWORK);
    }

    static byte[] query(String domain, int id) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(id >>> 8); out.write(id);
        out.write(1); out.write(0); // RD
        out.write(0); out.write(1);
        for (int i = 0; i < 6; i++) out.write(0);
        for (String part : domain.split("\\.")) {
            byte[] label = part.getBytes(StandardCharsets.US_ASCII);
            out.write(label.length);
            out.write(label, 0, label.length);
        }
        out.write(0);
        out.write(0); out.write(1); // A
        out.write(0); out.write(1); // IN
        return out.toByteArray();
    }

    static DnsMeasurement readDoh(InputStream input, long length, String domain, int id,
                                  long start) throws IOException {
        if (length > 65535) return failure(INVALID);
        byte[] body = new byte[65536];
        int n = 0;
        while (n < body.length) {
            int count = input.read(body, n, body.length - n);
            if (count < 0) break;
            n += count;
        }
        if (length >= 0 && n != length) return failure(INVALID);
        return response(body, n, domain, id, System.nanoTime() - start);
    }

    static DnsMeasurement response(byte[] data, int size, String domain, int id, long nanos) {
        if (size < 12 || size > data.length || size > 65535) return failure(INVALID);
        try {
            String reason = new Packet(data, size).validate(domain.toLowerCase(Locale.ROOT), id);
            return reason == null ? new DnsMeasurement(null, nanos / 1e6) : failure(reason);
        } catch (EOFException malformed) {
            return failure(INVALID);
        }
    }

    private static final class Packet {
        final byte[] data;
        final int size;
        int pos;

        Packet(byte[] data, int size) { this.data = data; this.size = size; }

        int u16() throws EOFException {
            if (pos + 2 > size) throw new EOFException();
            return ((data[pos++] & 255) << 8) | (data[pos++] & 255);
        }

        // Ponteiros DNS apontam para sufixos anteriores. Limita saltos e nome expandido.
        String name() throws EOFException {
            int at = pos, next = -1, jumps = 0;
            StringBuilder result = new StringBuilder();
            while (at < size) {
                int len = data[at++] & 255;
                if (len == 0) {
                    pos = next < 0 ? at : next;
                    return result.toString().toLowerCase(Locale.ROOT);
                }
                if ((len & 192) == 192) {
                    if (at >= size || ++jumps > 128) throw new EOFException();
                    int target = ((len & 63) << 8) | (data[at] & 255);
                    if (target < 12 || target >= at - 1) throw new EOFException();
                    if (next < 0) next = at + 1;
                    at = target;
                    continue;
                }
                if (len > 63 || at + len > size) throw new EOFException();
                if (result.length() > 0) result.append('.');
                for (int i = 0; i < len; i++) {
                    char c = (char) (data[at++] & 255);
                    if (c == '.') throw new EOFException();
                    result.append(c);
                }
                if (result.length() > 253) throw new EOFException();
            }
            throw new EOFException();
        }

        String validate(String domain, int id) throws EOFException {
            if (u16() != id) return INVALID;
            int flags = u16();
            // QR=1, opcode QUERY, TC=0 e bit Z reservado zerado. AD e CD são permitidos.
            if ((flags & 0xfa40) != 0x8000) return INVALID;
            int questions = u16(), answers = u16(), authorities = u16(), additional = u16();
            int code = flags & 15;
            if (questions == 1) {
                if (!name().equals(domain) || u16() != 1 || u16() != 1) return INVALID;
            } else if (questions != 0 || code == 0) return INVALID;

            Map<String, String> aliases = new HashMap<>();
            Set<String> addresses = new HashSet<>();
            boolean optSeen = false;
            for (int i = 0; i < answers + authorities + additional; i++) {
                String owner = name();
                int type = u16(), cls = u16();
                int ttlHigh = u16();
                u16();
                int length = u16();
                int end = pos + length;
                if (end > size) return INVALID;
                if (type == 41) { // OPT: parte estendida do RCODE
                    if (optSeen || i < answers + authorities || !owner.isEmpty()) return INVALID;
                    optSeen = true;
                    code |= (ttlHigh >>> 8) << 4;
                } else if (cls == 1 && type == 1) {
                    if (end - pos != 4) return INVALID;
                    if (i < answers) addresses.add(owner);
                } else if (cls == 1 && type == 5) {
                    String alias = name();
                    if (pos != end || alias.isEmpty()) return INVALID;
                    if (i < answers && aliases.put(owner, alias) != null) return INVALID;
                }
                pos = end;
            }
            if (pos != size) return INVALID;
            if (code != 0) return code < RCODES.length ? RCODES[code] : "RCODE " + code;
            if (answers == 0) return "sem dados (NODATA)";
            String owner = domain;
            for (int i = 0; owner != null && i <= aliases.size(); i++) {
                if (addresses.contains(owner)) return aliases.containsKey(owner) ? INVALID : null;
                owner = aliases.get(owner);
            }
            return INVALID;
        }
    }

    static final class Stats {
        private final List<Double> valid = new ArrayList<>();
        private final Map<String, Integer> errors = new LinkedHashMap<>();
        private double sum;
        int attempts;

        void add(DnsMeasurement sample) {
            attempts++;
            if (sample.error == null) {
                valid.add(sample.ms);
                Collections.sort(valid);
                sum += sample.ms;
            } else {
                errors.put(sample.error, errors.getOrDefault(sample.error, 0) + 1);
            }
        }

        boolean hasData() { return !valid.isEmpty(); }
        double success() { return attempts == 0 ? 0 : valid.size() * 100.0 / attempts; }
        double min() { return hasData() ? valid.get(0) : Double.NaN; }
        double average() { return hasData() ? sum / valid.size() : Double.NaN; }
        double median() {
            int n = valid.size();
            return n == 0 ? Double.NaN : (valid.get((n - 1) / 2) + valid.get(n / 2)) / 2;
        }
        double p95() {
            return hasData() ? valid.get((int) Math.ceil(valid.size() * 0.95) - 1) : Double.NaN;
        }

        String details() {
            StringBuilder text = new StringBuilder(String.format(Locale.getDefault(),
                    "Sucesso %.0f%% (%d/%d)", success(), valid.size(), attempts));
            if (hasData()) text.append(String.format(Locale.getDefault(),
                    " · mín %.0f ms · média %.0f ms · p95 %.0f ms", min(), average(), p95()));
            for (Map.Entry<String, Integer> e : errors.entrySet())
                text.append(" · ").append(e.getKey()).append(" ×").append(e.getValue());
            return text.toString();
        }
    }
}
