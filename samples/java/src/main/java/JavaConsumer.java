import com.adamratzman.spotify.SpotifyApiOptions;
import com.adamratzman.spotify.SpotifyClientApi;
import com.adamratzman.spotify.javainterop.SpotifyContinuation;
import com.adamratzman.spotify.models.Artist;
import com.adamratzman.spotify.models.SpotifySearchBestMatch;
import com.adamratzman.spotify.models.SpotifySearchResult;
import com.adamratzman.spotify.models.Token;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public final class JavaConsumer {
    private JavaConsumer() {}

    public static void main(String[] args) throws Exception {
        SpotifySearchBestMatch bestMatch = new SpotifySearchBestMatch();
        SpotifySearchResult legacy = new SpotifySearchResult(null, null, null, null, null, null);
        SpotifySearchResult search = new SpotifySearchResult(null, null, null, null, null, null, bestMatch);
        if (legacy.getBestMatch() != null
            || search.copy(null, null, null, null, null, null).getBestMatch() != bestMatch
            || search.copy(null, null, null, null, null, null, null).getBestMatch() != null) {
            throw new IllegalStateException("Java search-result constructor or copy compatibility failed.");
        }

        byte[] fixture;
        try (var stream = JavaConsumer.class.getResourceAsStream("/artist.json")) {
            fixture = Objects.requireNonNull(stream, "Missing artist.json fixture").readAllBytes();
        }

        AtomicInteger requests = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/artists/sample-artist", exchange -> {
            boolean authorized = exchange.getRequestMethod().equals("GET")
                && exchange.getRequestURI().getPath().equals("/v1/artists/sample-artist")
                && "Bearer offline-sample-token".equals(
                    exchange.getRequestHeaders().getFirst("Authorization"));
            requests.incrementAndGet();
            byte[] body = authorized
                ? fixture
                : "{\"error\":{\"status\":401,\"message\":\"Unexpected request\"}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.getResponseHeaders().set("Cache-Control", "private, max-age=60");
            exchange.sendResponseHeaders(authorized ? 200 : 401, body.length);
            try (var output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();

        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        try {
            SpotifyApiOptions options = new SpotifyApiOptions();
            options.setProxyBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
            options.setAutomaticRefresh(false);
            options.setUseCache(false);

            SpotifyClientApi api = new SpotifyClientApi(
                null,
                null,
                new Token("offline-sample-token", "Bearer", 3600, null, null),
                options);
            api.getArtists().getArtist("sample-artist", new SpotifyContinuation<Artist>() {
                @Override
                public void onSuccess(Artist artist) {
                    try {
                        if (artist == null || !"sample-artist".equals(artist.getId())
                            || !"Offline Sample Artist".equals(artist.getName())) {
                            throw new IllegalStateException("The SDK did not decode the expected artist.");
                        }
                    } catch (Throwable error) {
                        failure.set(error);
                    } finally {
                        completed.countDown();
                    }
                }

                @Override
                public void onFailure(Throwable error) {
                    failure.set(error);
                    completed.countDown();
                }
            });

            if (!completed.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException("The Java consumer callback did not complete.");
            }
            if (failure.get() != null) {
                throw new IllegalStateException("The Java consumer request failed.", failure.get());
            }
            if (requests.get() != 1) {
                throw new IllegalStateException("Expected one authorized local HTTP request.");
            }
            System.out.println("PASS: Java offline sample; callback and typed artist decode succeeded.");
        } finally {
            server.stop(0);
        }
    }
}
