package com.example.scoutingapp.data.supabase;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Minimal synchronous REST client for Supabase's PostgREST HTTP API. The tablets only ever
 * add rows (the table gives them INSERT permission and nothing else), so insert is the
 * only call. Every method is a blocking network call: always invoke from a background thread.
 */
public final class PostgrestClient {

    private static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");

    /** Postgres "unique_violation": the row's primary key (record_id) is already in the table. */
    private static final String PG_UNIQUE_VIOLATION = "23505";

    private final OkHttpClient client = SupabaseClientProvider.okHttpClient;
    private final String baseUrl = SupabaseClientProvider.SUPABASE_URL + "/rest/v1/";
    private final String apiKey = SupabaseClientProvider.SUPABASE_ANON_KEY;

    /** The database refused this particular row (e.g. a value failed a check). Retrying the
     *  same row won't help, but other rows may still upload fine. */
    public static final class RowRejectedException extends IOException {
        public RowRejectedException(String message) { super(message); }
    }

    /**
     * POST {table} with one row. Returns normally when the row is in the table, including
     * when it was already there from an earlier attempt (HTTP 409 on the primary key), so
     * retries are always safe.
     *
     * @throws RowRejectedException the database rejected this row's values (HTTP 400/422)
     * @throws IOException          network failure, bad key/permissions or a server error
     */
    public void insert(String table, JSONObject body) throws IOException {
        RequestBody requestBody = RequestBody.create(body.toString(), JSON_MEDIA_TYPE);
        Request.Builder request = new Request.Builder()
                .url(baseUrl + table)
                .header("apikey", apiKey)
                .header("Content-Type", "application/json")
                .header("Prefer", "return=minimal")
                .post(requestBody);
        // Legacy anon keys are JWTs and go in Authorization too. New publishable keys
        // (sb_publishable_...) belong only in the apikey header.
        if (apiKey != null && apiKey.startsWith("eyJ")) {
            request.header("Authorization", "Bearer " + apiKey);
        }

        try (Response response = client.newCall(request.build()).execute()) {
            if (response.isSuccessful()) return;
            String err = response.body() != null ? response.body().string() : "";
            int code = response.code();
            if (code == 409 && err.contains(PG_UNIQUE_VIOLATION)) return; // already uploaded
            String message = "Supabase insert failed (" + code + "): " + err;
            if (code == 400 || code == 422) throw new RowRejectedException(message);
            throw new IOException(message);
        }
    }
}
