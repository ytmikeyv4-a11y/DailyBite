package com.dailybite.shared.net;

import com.dailybite.shared.model.CloudOrderEvent;
import com.dailybite.shared.model.CloudStatusUpdate;
import com.dailybite.shared.model.CloudStoreStatus;
import com.dailybite.shared.model.CloudTiffinEvent;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight zero-login HTTPS + SSE cloud relay client connecting DailyBite User & Admin apps.
 */
public final class DailyBiteCloudClient {

    private static final String BASE_URL = "https://ntfy.sh/";

    // Isolated high-entropy channels separating Orders, Status updates, and Store Open/Closed state
    public static final String ORDERS_TOPIC = "dailybite_rkj_94f1c8a2d7b0_orders_v1";
    public static final String STATUS_TOPIC = "dailybite_rkj_94f1c8a2d7b0_status_v1";
    public static final String STORE_TOPIC = "dailybite_rkj_94f1c8a2d7b0_store_v1";

    private DailyBiteCloudClient() {}

    public static final class PollResult {
        public final List<CloudOrderEvent> orders = new ArrayList<>();
        public final List<CloudTiffinEvent> tiffins = new ArrayList<>();
        public long latestEpochSec = 0L;
    }

    public interface StreamListener {
        void onOrder(CloudOrderEvent order, long envelopeTimeSec);
        void onTiffin(CloudTiffinEvent tiffin, long envelopeTimeSec);
        void onConnected();
        void onError(Exception e);
    }

    public static boolean publishOrder(CloudOrderEvent event) {
        try {
            return postMessage(ORDERS_TOPIC, event.toJson().toString());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean publishTiffin(CloudTiffinEvent event) {
        try {
            return postMessage(ORDERS_TOPIC, event.toJson().toString());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean publishStatusUpdate(CloudStatusUpdate update) {
        try {
            return postMessage(STATUS_TOPIC, update.toJson().toString());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean publishStoreStatus(CloudStoreStatus status) {
        try {
            return postMessage(STORE_TOPIC, status.toJson().toString());
        } catch (Exception e) {
            return false;
        }
    }

    public static CloudStoreStatus fetchLatestStoreStatus() {
        HttpURLConnection conn = null;
        try {
            conn = openGet(BASE_URL + STORE_TOPIC + "/json?poll=1&since=all", 3500, 4500);
            if (conn.getResponseCode() != 200) return null;

            CloudStoreStatus latest = null;
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    JSONObject payload = unwrapPayload(line, null);
                    CloudStoreStatus parsed = CloudStoreStatus.fromJson(payload);
                    if (parsed != null && (latest == null || parsed.updatedAt >= latest.updatedAt)) {
                        latest = parsed;
                    }
                }
            }
            return latest;
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static List<CloudStatusUpdate> pollStatusUpdates(long sinceEpochSec) {
        List<CloudStatusUpdate> updates = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            String since = sinceEpochSec > 0 ? String.valueOf(sinceEpochSec) : "12h";
            conn = openGet(BASE_URL + STATUS_TOPIC + "/json?poll=1&since=" + since, 4000, 6000);
            if (conn.getResponseCode() != 200) return updates;

            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    JSONObject payload = unwrapPayload(line, null);
                    CloudStatusUpdate parsed = CloudStatusUpdate.fromJson(payload);
                    if (parsed != null) updates.add(parsed);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return updates;
    }

    public static PollResult pollOrdersAndTiffins(long sinceEpochSec) {
        PollResult result = new PollResult();
        HttpURLConnection conn = null;
        try {
            String since = sinceEpochSec > 0 ? String.valueOf(sinceEpochSec) : "all";
            conn = openGet(BASE_URL + ORDERS_TOPIC + "/json?poll=1&since=" + since, 5000, 7000);
            if (conn.getResponseCode() != 200) return result;

            long[] tsHolder = new long[]{0L};
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    JSONObject payload = unwrapPayload(line, tsHolder);
                    if (payload == null) continue;
                    if (tsHolder[0] > result.latestEpochSec) {
                        result.latestEpochSec = tsHolder[0];
                    }
                    CloudOrderEvent order = CloudOrderEvent.fromJson(payload);
                    if (order != null) {
                        result.orders.add(order);
                        continue;
                    }
                    CloudTiffinEvent tiffin = CloudTiffinEvent.fromJson(payload);
                    if (tiffin != null) {
                        result.tiffins.add(tiffin);
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return result;
    }

    /**
     * Blocking SSE listener loop returning when stopped becomes true or stream closes/errors.
     */
    public static void streamOrdersSse(long sinceEpochSec, AtomicBoolean stopped, StreamListener listener) {
        HttpURLConnection conn = null;
        try {
            String since = sinceEpochSec > 0 ? String.valueOf(sinceEpochSec) : "all";
            conn = openGet(BASE_URL + ORDERS_TOPIC + "/sse?since=" + since, 8000, 65000);
            if (conn.getResponseCode() != 200) {
                throw new IllegalStateException("HTTP " + conn.getResponseCode());
            }
            if (listener != null) listener.onConnected();

            long[] tsHolder = new long[]{0L};
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while (!stopped.get() && (line = br.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("data:")) continue;
                    String jsonRaw = trimmed.substring(5).trim();
                    JSONObject payload = unwrapPayload(jsonRaw, tsHolder);
                    if (payload == null) continue;
                    CloudOrderEvent order = CloudOrderEvent.fromJson(payload);
                    if (order != null && listener != null) {
                        listener.onOrder(order, tsHolder[0]);
                        continue;
                    }
                    CloudTiffinEvent tiffin = CloudTiffinEvent.fromJson(payload);
                    if (tiffin != null && listener != null) {
                        listener.onTiffin(tiffin, tsHolder[0]);
                    }
                }
            }
        } catch (Exception e) {
            if (!stopped.get() && listener != null) {
                listener.onError(e);
            }
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean postMessage(String topic, String bodyText) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(BASE_URL + topic).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
            byte[] data = bodyText.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(data);
            }
            int code = conn.getResponseCode();
            return code >= 200 && code < 300;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static HttpURLConnection openGet(String urlStr, int connectTimeoutMs, int readTimeoutMs) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(connectTimeoutMs);
        conn.setReadTimeout(readTimeoutMs);
        conn.setUseCaches(false);
        return conn;
    }

    private static JSONObject unwrapPayload(String envelopeLine, long[] outTimeSec) {
        try {
            String trimmed = envelopeLine != null ? envelopeLine.trim() : "";
            if (trimmed.isEmpty() || !trimmed.startsWith("{")) return null;
            JSONObject env = new JSONObject(trimmed);
            if (!"message".equals(env.optString("event"))) return null;
            if (outTimeSec != null) {
                outTimeSec[0] = env.optLong("time", 0L);
            }
            String msg = env.optString("message", "").trim();
            if (!msg.startsWith("{")) return null;
            return new JSONObject(msg);
        } catch (Exception e) {
            return null;
        }
    }
}
