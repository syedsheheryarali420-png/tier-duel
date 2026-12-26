package tierduel;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Looks up each player once on MCTiers, one request at a time. */
final class Tiers {
    record Rank(int tier, int pos, boolean retired) {
        String label() { return (retired ? "R" : "") + (pos == 0 ? "HT" : "LT") + tier; }
        int order() { return tier * 2 + pos; }
    }
    static final Map<UUID, Map<String, Rank>> CACHE = new ConcurrentHashMap<>();
    private static final Set<UUID> PENDING = ConcurrentHashMap.newKeySet();
    static volatile int version;
    static volatile String error = "";

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tierduel"); t.setDaemon(true); return t;
    });

    static void request(UUID id) {
        if (CACHE.containsKey(id) || !PENDING.add(id)) return;
        QUEUE.submit(() -> fetch(id));
    }

    static int pending() { return PENDING.size(); }

    private static void fetch(UUID id) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(
                    "https://mctiers.net/api/v2/profile/" + id.toString().replace("-", "")))
                .header("User-Agent", "TierDuel/1.0").timeout(Duration.ofSeconds(8)).build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 404) {
                CACHE.put(id, Map.of());
            } else if (res.statusCode() == 200) {
                Map<String, Rank> ranks = new HashMap<>();
                JsonObject all = JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonObject("rankings");
                for (var e : all.entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    ranks.put(e.getKey(), new Rank(o.get("tier").getAsInt(), o.get("pos").getAsInt(),
                        o.has("retired") && o.get("retired").getAsBoolean()));
                }
                CACHE.put(id, ranks);
                error = "";
            } else {
                error = "MCTiers error " + res.statusCode() + ", reopen to retry";
            }
            Thread.sleep(150);
        } catch (Exception e) {
            error = "Lookup failed: " + e.getClass().getSimpleName();
        } finally {
            PENDING.remove(id);
            version++;
        }
    }
}
