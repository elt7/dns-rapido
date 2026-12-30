package com.diego.dnsrapido;

import java.io.ByteArrayInputStream;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import java.util.Objects;

public class TestDns {
    static final String NAME = "example.org";
    static final int ID = 0xabcd;
    static final byte[] ADDRESS = {(byte) 0xc0, 12, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4, 1, 2, 3, 4};
    static int tests;

    static void check(String name, boolean ok) {
        if (!ok) throw new AssertionError(name);
        tests++;
    }

    static byte[] packet(int flags, int answers, byte[]... records) {
        byte[] data = DnsMeasurement.query(NAME, ID);
        data[2] = (byte) (flags >>> 8);
        data[3] = (byte) flags;
        data[7] = (byte) answers;
        for (byte[] record : records) {
            int offset = data.length;
            data = Arrays.copyOf(data, offset + record.length);
            System.arraycopy(record, 0, data, offset, record.length);
        }
        return data;
    }

    static DnsMeasurement measure(byte[] data, int ms) {
        return DnsMeasurement.response(data, data.length, NAME, ID, ms * 1000000L);
    }

    static void expect(String name, byte[] data, String reason) {
        check(name, Objects.equals(reason, measure(data, 1).error));
    }

    public static void main(String[] args) throws Exception {
        String invalid = DnsMeasurement.INVALID;
        byte[] good = packet(0x8180, 1, ADDRESS);
        expect("A comprimido", good, null);
        expect("AD e CD", packet(0x81b0, 1, ADDRESS), null);
        for (int length = 0; length < good.length; length++) {
            check("truncado em " + length, invalid.equals(
                    DnsMeasurement.response(good, length, NAME, ID, 1).error));
        }
        check("ID", invalid.equals(DnsMeasurement.response(good, good.length, NAME, 0, 1).error));
        check("pergunta", invalid.equals(DnsMeasurement.response(good, good.length, "outro.org", ID, 1).error));
        expect("QR", packet(0x0180, 1, ADDRESS), invalid);
        expect("opcode", packet(0x8980, 1, ADDRESS), invalid);
        expect("TC", packet(0x8380, 1, ADDRESS), invalid);
        expect("Z", packet(0x81c0, 1, ADDRESS), invalid);
        expect("ANCOUNT incorreto", packet(0x8180, 2, ADDRESS), invalid);
        expect("NODATA", packet(0x8180, 0), "sem dados (NODATA)");
        expect("NXDOMAIN", packet(0x8183, 0), "NXDOMAIN");
        expect("SERVFAIL", packet(0x8182, 0), "SERVFAIL");
        expect("REFUSED", packet(0x8185, 0), "REFUSED");
        expect("erro mesmo com A", packet(0x8183, 1, ADDRESS), "NXDOMAIN");
        byte[] opt = {0, 0, 41, 4, 0, 1, 0, 0, 0, 0, 0};
        byte[] extended = packet(0x8180, 1, ADDRESS, opt);
        extended[11] = 1;
        expect("RCODE estendido", extended, "RCODE 16");
        byte[] broken = good.clone();
        broken[26] = 28;
        expect("pergunta AAAA", broken, invalid);
        broken = good.clone();
        broken[28] = 3;
        expect("classe diferente", broken, invalid);
        broken = good.clone();
        broken[11] = 1;
        expect("adicional ausente", broken, invalid);
        broken = good.clone();
        broken[5] = 0;
        expect("sem pergunta", broken, invalid);
        broken = good.clone();
        broken[broken.length - 5] = 3;
        expect("A malformado", broken, invalid);
        byte[] other = ADDRESS.clone();
        other[1] = 20; // org
        expect("A de outro nome", packet(0x8180, 1, other), invalid);
        other[1] = 29;
        expect("ponteiro circular", packet(0x8180, 1, other), invalid);
        byte[] alias = {(byte) 0xc0, 12, 0, 5, 0, 1, 0, 0, 0, 60, 0, 4, 1, 'a', (byte) 0xc0, 12};
        expect("CNAME sem destino", packet(0x8180, 1, alias), invalid);
        expect("CNAME e A conflitantes", packet(0x8180, 2, alias, ADDRESS), invalid);
        other[1] = 41;
        expect("CNAME e A", packet(0x8180, 2, alias, other), null);
        check("DoH sem Content-Length", DnsMeasurement.readDoh(new ByteArrayInputStream(good),
                -1, NAME, ID, System.nanoTime()).error == null);
        check("DoH truncado", invalid.equals(DnsMeasurement.readDoh(new ByteArrayInputStream(good),
                good.length + 1, NAME, ID, System.nanoTime()).error));
        check("DoH acima de 65535", invalid.equals(DnsMeasurement.readDoh(
                new ByteArrayInputStream(new byte[65536]), -1, NAME, ID, 0).error));

        DnsMeasurement.Stats udp = new DnsMeasurement.Stats();
        udp.add(DnsMeasurement.exception(new SocketTimeoutException()));
        udp.add(DnsMeasurement.exception(new SocketException()));
        udp.add(measure(packet(0x8183, 0), 0));
        udp.add(measure(broken, 0));
        check("sem sucesso", udp.success() == 0 && !udp.hasData()
                && Double.isNaN(udp.median()) && Double.isNaN(udp.p95()));
        for (String reason : new String[]{"timeout", "rede/socket", "NXDOMAIN", invalid})
            check(reason, udp.details().contains(reason));
        udp.add(measure(good, 15));
        check("uma amostra", udp.median() == 15 && udp.p95() == 15);
        udp.add(measure(good, 1));
        udp.add(measure(good, 7));
        check("mediana ímpar", udp.median() == 7);
        udp.add(measure(good, 4));
        check("mediana par", udp.median() == 5.5);
        check("só válidas", udp.success() == 50 && udp.min() == 1 && udp.average() == 6.75 && udp.p95() == 15);
        DnsMeasurement.Stats https = new DnsMeasurement.Stats();
        for (int i = 20; i > 0; i--) https.add(measure(good, i));
        check("p95 por posto", https.p95() == 19 && https.median() == 10.5);
        check("independência", udp.success() == 50 && https.success() == 100);
        System.out.println(tests + " verificações passaram");
    }
}
