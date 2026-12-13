package com.nextgis.mobile.reliability;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.nextgis.mobile.reliability.Sync02Receiver.*;

/** Loopback-only authority and NGW fixture. Only public rows leave the projection. */
final class Sync02Source implements Feed, AutoCloseable {
    static final String A = "tikhvin", B = "shugozero";
    static final long ONE = 100000001, TWO = 100000002;
    static final class Cut {
        String district, parent, stamp = "initial";
        Cut(String d, String p) { district = d; parent = p; }
    }
    static final class Vertex {
        String parent, vertex;
        int x;
        Vertex(String p, String v, int x) { parent = p; vertex = v; this.x = x; }
    }
    static final class Detail {
        double length;
        String part = "полигон";
        Detail(double length) { this.length = length; }
    }
    final TreeMap<Long,Cut> cuts = new TreeMap<>();
    final TreeMap<Long,Vertex> vertices = new TreeMap<>();
    final Map<String,Detail> details = new HashMap<>();
    final String district;
    String generation = "gen1", rights = "read-pair", schema = "demo-66-13";
    int year = 2026;
    long floor = 1, high = 100;
    boolean covered = true, access = true;
    int pageSize = 2;
    List<Page> pages = new ArrayList<>();
    Window header;
    private int index;
    private final ServerSocket server;
    private final Thread worker;
    volatile String fault = "";
    volatile String invalidRequest;
    private volatile Map<Integer,Map<Long,String>> snapshots;
    private SortedMap<Long,String> previous = new TreeMap<>();
    private String liveToken;
    int padding;

    Sync02Source(String d) throws Exception {
        district = d;
        cuts.put(11L, new Cut(A, "parent-1"));
        cuts.put(12L, new Cut(A + ", " + B, "parent-2"));
        cuts.put(13L, new Cut(B, "parent-3"));
        add(ONE, "parent-1", 10);
        add(TWO, "parent-2", 20);
        add(TWO+1, "parent-3", 30);
        server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        worker = new Thread(this::serve, "sync02-loopback");
        worker.start();
        prepare(0);
    }

    void add(long id, String parent, int x) {
        vertices.put(id, new Vertex(parent, "vertex-" + id, x));
        details.put("vertex-" + id, new Detail(x + .125));
    }

    String scope() throws Exception {
        return hash(new JSONArray().put("fixture/1831").put(generation).put(ACCOUNT)
                .put(rights).put(district.isEmpty() ? 1403 : A.equals(district) ? 1891 : 1892)
                .put(district).put(schema).put(year).put(CUT).put(POINT).put("read-only").toString());
    }

    private boolean visible(Cut cut) {
        if (district.isEmpty()) return true;
        if (cut.district == null) return false;
        for (String token : cut.district.split(",")) if (token.trim().equals(district)) return true;
        return false;
    }

    private JSONObject feature(int l, long id, Cut c, String geom, double measure, String stamp)
            throws Exception {
        JSONObject fields = new JSONObject();
        fields.put("district", c.district == null ? JSONObject.NULL : c.district);
        fields.put("id_", c.parent);
        fields.put("measure", measure);
        fields.put("attribute_stamp", stamp);
        for (int i = 4; i < width(l); i++)
            fields.put("attr_" + i, i % 3 == 0 ? JSONObject.NULL : "value-" + i);
        return new JSONObject().put("id", id).put("fields", fields).put("geom", geom);
    }

    private Map<Integer,Map<Long,String>> project() throws Exception {
        Map<Integer,Map<Long,String>> rows = new HashMap<>();
        for (int l : LAYERS) rows.put(l, new TreeMap<>());
        Map<String,Cut> parents = new HashMap<>();
        for (Map.Entry<Long,Cut> e : cuts.entrySet()) {
            Cut cut = e.getValue();
            if (!visible(cut)) continue;
            require(parents.put(cut.parent, cut) == null);
            rows.get(CUT).put(e.getKey(), feature(CUT, e.getKey(), cut,
                    "POLYGON ((1 1, 70 1, 70 70, 1 70, 1 1))", 7.25, cut.stamp).toString());
        }
        Set<String> joined = new HashSet<>();
        for (Map.Entry<Long,Vertex> e : vertices.entrySet()) {
            Vertex v = e.getValue();
            Cut cut = parents.get(v.parent);
            Detail detail = details.get(v.vertex);
            if (cut == null || detail == null || !"полигон".equals(detail.part)) continue;
            require(joined.add(v.vertex));
            rows.get(POINT).put(e.getKey(), feature(POINT, e.getKey(), cut,
                    "POINT (" + v.x + " 10)", detail.length, v.vertex).toString());
        }
        return rows;
    }

    // Synthetic server owns old membership. Diff computing is private, never sent to the receiver.
    void prepare(long low, long... repeat) throws Exception {
        Map<Integer,Map<Long,String>> projected = project();
        SortedMap<Long,Row> rows = new TreeMap<>();
        SortedMap<Long,String> current = new TreeMap<>();
        for (int l : LAYERS) for (Map.Entry<Long,String> e : projected.get(l).entrySet()) {
            Row r = Row.decode(l, new JSONObject(e.getValue()), district);
            long k = key(l, r.id);
            rows.put(k, r);
            current.put(k, r.fingerprint());
        }
        snapshots = projected;
        high += 2;
        header = new Window(VERSION, ORDER, scope(), low, high, floor, covered, digest(rows));
        liveToken = header.token();
        pages = new ArrayList<>();
        List<Event> events = new ArrayList<>();
        Set<Long> union = new TreeSet<>(previous.keySet());
        union.addAll(current.keySet());
        long n = 0;
        for (long k : union) {
            if (Objects.equals(previous.get(k), current.get(k))) continue;
            int l = (int)(k >>> 32);
            long id = (int)k;
            if (l == CUT && fault.equals("missedStamp")) continue;
            events.add(new Event(low, ++n, l, id, current.get(k)));
            for (long extra : repeat) if (extra == id)
                events.add(new Event(low, ++n, l, id, current.get(k)));
        }
        String after = "";
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < events.size(); i++) {
            if (i % pageSize == 0) pages.add(new Page(liveToken, after));
            Event event = events.get(i);
            pages.get(pages.size() - 1).events.add(event);
            body.append('\n').append(event.encode());
            after = event.position();
        }
        Page end = new Page(liveToken, after);
        end.count = events.size();
        end.seal = hash(liveToken + body);
        pages.add(end);
    }

    void confirm() throws Exception {
        previous.clear();
        for (int l : LAYERS) for (String item : snapshots.get(l).values()) {
            Row r = Row.decode(l, new JSONObject(item), district);
            previous.put(key(l, r.id), r.fingerprint());
        }
    }

    @Override public Window open(long pos) throws Exception {
        if (!access) throw new Denied();
        index = 0;
        return header;
    }

    @Override public Page next(String token, String after) throws Exception {
        if (index == 1 && fault.equals("page")) throw new EOFException();
        if (index >= pages.size()) return null;
        return pages.get(index++);
    }

    @Override public boolean current(String token) throws Exception {
        if (!access) throw new Denied();
        return token.equals(liveToken) && scope().equals(header.scope) && high == header.high;
    }

    @Override public String base(int layer, String district) throws Exception {
        require(this.district.equals(district));
        return "http://127.0.0.1:" + server.getLocalPort() + "/api/resource/" + layer
                + "/feature/?extensions=&geom=yes&scope=" + URLEncoder.encode(district, "UTF-8")
                + "&pad=" + new String(new char[padding]).replace('\0', 'a');
    }

    private void serve() {
        while (!server.isClosed()) {
            try (Socket client = server.accept()) {
                client.setSoTimeout(5000);
                BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), UTF_8));
                String request = in.readLine();
                if (request == null) continue;
                for (String line; (line = in.readLine()) != null && !line.isEmpty();) {}
                String target = request.split(" ")[1];
                int layer = Integer.parseInt(target.split("/")[3]);
                String all = base(layer, district);
                String absolute = "http://127.0.0.1:" + server.getLocalPort() + target;
                boolean full = absolute.equals(all);
                Map<Long,String> rows = snapshots.get(layer);
                List<String> result = new ArrayList<>();
                if (full) result.addAll(rows.values());
                else {
                    String prefix = all + "&fld_id__in=";
                    require(absolute.startsWith(prefix) && absolute.getBytes(UTF_8).length <= URL_LIMIT);
                    String[] ids = URLDecoder.decode(absolute.substring(prefix.length()), "UTF-8").split(",");
                    require(ids.length <= ID_LIMIT);
                    for (String id : ids) {
                        String item = rows.get(Long.parseLong(id));
                        if (item != null) result.add(item);
                    }
                }
                int status = 200;
                String mode = fault;
                if (mode.equals("401") || mode.equals("403") || mode.equals("206"))
                    status = Integer.parseInt(mode);
                if (!full && !result.isEmpty()) {
                    if (mode.equals("ignored")) result = new ArrayList<>(rows.values());
                    if (mode.equals("duplicate")) result.set(result.size() - 1, result.get(0));
                    if (mode.equals("missing")) result.remove(0);
                    if (mode.equals("geometry")) {
                        JSONObject row = new JSONObject(result.get(0));
                        result.set(0, row.put("geom", "POINT (999 20)").toString());
                    }
                    if (mode.equals("field") || mode.equals("absent")) {
                        JSONObject row = new JSONObject(result.get(0));
                        if (mode.equals("field")) row.getJSONObject("fields").put("attr_11", "other");
                        else row.getJSONObject("fields").remove("attr_11");
                        result.set(0, row.toString());
                    }
                }
                if (full && mode.equals("shortControl") && !result.isEmpty()) result.remove(0);
                byte[] bytes = ("[" + String.join(",", result) + "]").getBytes(UTF_8);
                OutputStream out = client.getOutputStream();
                out.write(("HTTP/1.1 " + status + " Fixture\r\nContent-Type: application/json\r\n"
                        + "Connection: close\r\nContent-Length: " + bytes.length + "\r\n\r\n").getBytes(UTF_8));
                out.write(bytes, 0, mode.equals("disconnect") ? bytes.length / 2 : bytes.length);
                out.flush();
            } catch (Exception error) {
                if (!server.isClosed() && !(error instanceof SocketException))
                    invalidRequest = error.toString();
            }
        }
    }

    @Override public void close() throws Exception {
        server.close();
        worker.join(5000);
        require(!worker.isAlive() && invalidRequest == null);
    }
}
